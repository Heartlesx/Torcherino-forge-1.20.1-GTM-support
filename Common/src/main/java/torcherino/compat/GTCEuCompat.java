package torcherino.compat;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * GTCEu (GregTech Modern 1.20.1) 兼容层，由 TorcherinoBlockEntity 的额外 tick 循环调用。
 *
 * <p>目标语义（与 1.12.2 特供版一致）：
 * <ul>
 *   <li>耗能机器：只推进配方进度，不消耗 EU —— 加速不额外耗电。</li>
 *   <li>发电机：不推进燃烧进度（燃料/蒸汽保持 1x），每个额外 tick 走一次真实的
 *       tick 输出路径（EURecipeCapability → 能量容器），所以发电量 ×(1+速度)。</li>
 *   <li>单方块蒸汽锅炉：不推进燃烧进度（煤炭保持 1x），每个额外 tick 直接补一份蒸汽
 *       （原版每 10 tick 产一次，这里补它的 1/10），水仍由真实 tick 按原速消耗。</li>
 *   <li>蒸汽加工机（SimpleSteamMachine 的低/高压机、SteamParallelMultiblockMachine）：与耗能机器一样
 *       只推进度，蒸汽由 SteamEnergyRecipeHandler 在真实 tick 里按原速消耗（蒸汽 1x）。</li>
 *   <li>自定义推进逻辑、蒸汽矿机、没有能量容器的其他机器（大锅炉等）：回退完整 tick。</li>
 *   <li>其他方块实体、无配方逻辑、反射失败：回退完整 tick。</li>
 * </ul>
 *
 * <p>GTCEu 7.4.1 的事实（javap 核对）：
 * <ul>
 *   <li>{@code RecipeLogic.serverTick() → handleRecipeWorking() → handleTickRecipe(recipe)}，
 *       handleTickRecipe 里 progress 自增；{@code setProgress(int)} 只写字段。</li>
 *   <li>发电机的每 tick 发电是 recipe 的 tickOutputs（{@code GTRecipeBuilder.EUt(负数)}），
 *       由 {@code handleTickRecipeIO(recipe, IO.OUT)} 推进能量容器；燃料在 setupRecipe 时消耗。</li>
 *   <li>没有 FuelRecipeLogic / EnergyContainerHandler；单方块发电机是 SimpleGeneratorMachine
 *       （isEnergyEmitter），多方块是 WorkableElectricMultiblockMachine（isGenerator + energyContainer 字段）。</li>
 * </ul>
 *
 * <p>全部通过反射访问 GTCEu 类，GTCEu 保持可选依赖。诊断日志前缀 {@code [Torcherino-GTCE]}，
 * 每种原因只打一次（key 带类名，避免 1.12.2 版"固定 key 吞日志"的坑）。
 */
public final class GTCEuCompat {

    private static final Logger LOGGER = LogManager.getLogger("torcherino-gtceu");

    private static final String RECIPE_LOGIC_NAME = "com.gregtechceu.gtceu.api.machine.trait.RecipeLogic";

    private static final Class<?> MACHINE_BLOCK_ENTITY = loadClass("com.gregtechceu.gtceu.api.blockentity.MetaMachineBlockEntity");
    private static final Class<?> RECIPE_LOGIC = loadClass(RECIPE_LOGIC_NAME);
    private static final Class<?> RECIPE_HELPER = loadClass("com.gregtechceu.gtceu.api.recipe.RecipeHelper");
    private static final Class<?> IO = loadClass("com.gregtechceu.gtceu.api.capability.recipe.IO");

    private static final Class<?> STEAM_BOILER = loadClass("com.gregtechceu.gtceu.api.machine.steam.SteamBoilerMachine");
    private static final Class<?> STEAM_MACHINE = loadClass("com.gregtechceu.gtceu.api.machine.steam.SteamMachine");
    private static final Class<?> STEAM_PARALLEL_MULTIBLOCK = loadClass("com.gregtechceu.gtceu.common.machine.multiblock.steam.SteamParallelMultiblockMachine");
    private static final Class<?> STEAM_MINER = loadClass("com.gregtechceu.gtceu.common.machine.steam.SteamMinerMachine");
    private static final Class<?> GT_MATERIALS = loadClass("com.gregtechceu.gtceu.common.data.GTMaterials");
    private static final Class<?> FLUID_ACTION = loadClass("net.minecraftforge.fluids.capability.IFluidHandler$FluidAction");

    private static final Method GET_META_MACHINE = findMethod(MACHINE_BLOCK_ENTITY, "getMetaMachine");
    private static final Method MATCH_TICK_RECIPE = findStaticMethod(RECIPE_HELPER, "matchTickRecipe", 2);
    private static final Object IO_OUT = enumConstant(IO, "OUT");

    private static final Method GET_TOTAL_STEAM_OUTPUT = findMethod(STEAM_BOILER, "getTotalSteamOutput");
    private static final Method GET_CURRENT_TEMPERATURE = findMethod(STEAM_BOILER, "getCurrentTemperature");
    private static final Field STEAM_TANK = findField(STEAM_BOILER, "steamTank");
    private static final Field WATER_TANK = findField(STEAM_BOILER, "waterTank");
    private static final Object STEAM_MATERIAL = staticFieldValue(GT_MATERIALS, "Steam");
    private static final Method MATERIAL_GET_FLUID = STEAM_MATERIAL == null
            ? null : findMethodWithParams(STEAM_MATERIAL.getClass(), "getFluid", int.class);
    private static final Object FLUID_EXECUTE = enumConstant(FLUID_ACTION, "EXECUTE");
    private static final Method TANK_GET_FLUID_IN_TANK = findMethodByNameAndArity(loadClass("com.gregtechceu.gtceu.api.machine.trait.NotifiableFluidTank"), "getFluidInTank", 1);
    private static final Method TANK_FILL_INTERNAL = findMethodByNameAndArity(loadClass("com.gregtechceu.gtceu.api.machine.trait.NotifiableFluidTank"), "fillInternal", 2);
    private static final Method FLUID_STACK_GET_AMOUNT = findMethodByNameAndArity(loadClass("net.minecraftforge.fluids.FluidStack"), "getAmount", 0);

    private static final Object UNSUPPORTED = new Object();

    /** 配方逻辑类的句柄缓存；解析失败存 UNSUPPORTED 哨兵，避免反复重试。 */
    private static final Map<Class<?>, Object> LOGIC_CACHE = new ConcurrentHashMap<>();
    /** 机器类 → getRecipeLogic() 方法 / UNSUPPORTED。 */
    private static final Map<Class<?>, Object> GET_LOGIC_CACHE = new ConcurrentHashMap<>();
    /** 机器类 → isGenerator() / isEnergyEmitter() 方法 / UNSUPPORTED。 */
    private static final Map<Class<?>, Object> GENERATOR_METHOD_CACHE = new ConcurrentHashMap<>();
    private static final Map<Class<?>, Object> EMITTER_METHOD_CACHE = new ConcurrentHashMap<>();
    /** 机器类 → energyContainer 字段 / UNSUPPORTED。 */
    private static final Map<Class<?>, Object> CONTAINER_FIELD_CACHE = new ConcurrentHashMap<>();

    private static final Set<String> LOGGED = Collections.newSetFromMap(new ConcurrentHashMap<String, Boolean>());

    private GTCEuCompat() {
    }

    /** Implemented only when the optional Forge recipe optimization is active. */
    public interface AcceleratedLogic {
        void torcherino$markAccelerated(Object blockEntity);
    }

    public static boolean isMachine(Object blockEntity) {
        return MACHINE_BLOCK_ENTITY != null && MACHINE_BLOCK_ENTITY.isInstance(blockEntity);
    }

    public static boolean tick(Object blockEntity) {
        return tick(blockEntity, 1) != 0;
    }

    /** 返回接管的额外次数。零表示调用一次原 ticker 后重新判断。 */
    public static int tick(Object blockEntity, int remaining) {
        return tick(blockEntity, remaining, null);
    }

    public static int tick(Object blockEntity, int remaining, TorchProfile.Target target) {
        if (MACHINE_BLOCK_ENTITY == null || GET_META_MACHINE == null || RECIPE_LOGIC == null
                || !MACHINE_BLOCK_ENTITY.isInstance(blockEntity)) {
            return 0;
        }
        try {
            Object machine = GET_META_MACHINE.invoke(blockEntity);
            if (machine == null) {
                return remaining; // 机器尚未加载：跳过额外 tick
            }
            MachineMeta meta = machineMeta(machine.getClass());
            if (meta == null) {
                return 0;
            }
            Object recipeLogic = meta.getRecipeLogic.invoke(machine);
            if (recipeLogic == null) {
                logOnce("no-logic:" + machine.getClass().getName(),
                        "no recipe logic on " + machine.getClass().getName());
                return 0;
            }
            if (target != null) target.track(recipeLogic);
            if (recipeLogic instanceof AcceleratedLogic accelerated && remaining > 0) {
                accelerated.torcherino$markAccelerated(blockEntity);
            }
            LogicAccess access = logicAccess(recipeLogic.getClass());
            if (access == null) {
                logOnce("no-access:" + recipeLogic.getClass().getName(),
                        "falling back for " + recipeLogic.getClass().getName() + ": layout not recognized");
                return 0;
            }
            if (!access.batchSafe) {
                remaining = 1;
            }
            if (!access.isWorking(recipeLogic)) {
                return remaining; // 未运行：跳过额外 tick，等正常 tick 处理
            }
            if (isGenerator(machine)) {
                return boostEnergyOutput(machine, recipeLogic, access) ? 1 : 0;
            }
            if (!access.standardProgress) {
                logOnce("custom-progress:" + recipeLogic.getClass().getName(),
                        "falling back for " + recipeLogic.getClass().getName() + ": custom recipe progress");
                return 0; // 自定义推进逻辑：维持原版完整 tick
            }
            if (STEAM_BOILER != null && STEAM_BOILER.isInstance(machine)) {
                return boostSteamOutput(machine) ? 1 : 0;
            }
            if (!hasEnergyContainer(machine) && !isSteamProcessor(machine)) {
                logOnce("no-energy:" + machine.getClass().getName(),
                        "falling back for " + machine.getClass().getName() + ": no energy container");
                return 0; // 大锅炉、蒸汽矿机、炭窑等：完整 tick，燃料与产出同倍率
            }
            int maxProgress = access.getMaxProgress(recipeLogic);
            if (maxProgress <= 0) {
                return remaining; // 没有有效配方
            }
            int progress = access.getProgress(recipeLogic);
            if (progress < maxProgress) {
                // 留到 maxProgress，让真实 tick 去触发 onRecipeFinish 并产出物品，
                // 避免这里直接完成导致产物/结算重复或跳过。
                access.setProgress(recipeLogic, (int) Math.min((long) progress + remaining, maxProgress));
            }
            if (!access.advanceLogged) {
                logOnce("advance:" + recipeLogic.getClass().getName(),
                        "progress acceleration active for " + recipeLogic.getClass().getName());
                access.advanceLogged = true;
            }
            return remaining;
        } catch (Throwable failure) {
            logOnce("error:" + failure.getClass().getName(), "reflection failure: " + failure);
            return 0; // 反射失败：维持原版行为
        }
    }

    /**
     * 发电机：不推进燃烧进度（燃料/蒸汽保持 1x），走一次真实的 tick 输出。
     *
     * <p>先 matchTickRecipe 确认 tick 输入充足（否则真实 tick 也会停），再只调
     * handleTickRecipeIO(OUT)。不调 handleTickRecipeIO(IN)，所以额外 tick 不额外烧燃料/蒸汽。
     */
    private static boolean boostEnergyOutput(Object machine, Object recipeLogic, LogicAccess access) throws Exception {
        Object recipe = access.getLastRecipe(recipeLogic);
        if (recipe == null || !hasTick(recipe)) {
            return true; // 没有 tick 数据可输出
        }
        if (MATCH_TICK_RECIPE == null || access.handleTickRecipeIO == null || IO_OUT == null) {
            logOnce("no-boost-hooks:" + recipeLogic.getClass().getName(),
                    "energy boost disabled for " + recipeLogic.getClass().getName() + ": hooks missing");
            return true;
        }
        Object matched = MATCH_TICK_RECIPE.invoke(null, machine, recipe);
        if (!isSuccess(matched)) {
            return true; // tick 输入不足：让真实 tick 去等待/停机
        }
        access.handleTickRecipeIO.invoke(recipeLogic, recipe, IO_OUT);
        logOnce("boost:" + recipeLogic.getClass().getName(),
                "energy boost active for " + recipeLogic.getClass().getName() + " (fuel kept at 1x)");
        return true;
    }

    private static boolean isGenerator(Object machine) {
        return invokeBoolean(EMITTER_METHOD_CACHE, machine, "isEnergyEmitter")
                || invokeBoolean(GENERATOR_METHOD_CACHE, machine, "isGenerator");
    }

    /**
     * 单方块蒸汽锅炉：不推进燃烧进度（煤炭 1x），每个额外 tick 只补一份蒸汽。
     *
     * <p>原版每 10 个 offset tick 才产一次：`getTotalSteamOutput()` 的 1/10 就是我们每个额外 tick 该补的量。
     * 温度不到 100 或水箱没水时不补（防止凭空产汽）；水的消耗仍由真实 tick 负责（1 mB / 10 tick，保持 1x）。
     */
    private static boolean boostSteamOutput(Object machine) throws Exception {
        if (GET_TOTAL_STEAM_OUTPUT == null || GET_CURRENT_TEMPERATURE == null || STEAM_TANK == null || WATER_TANK == null
                || STEAM_MATERIAL == null || MATERIAL_GET_FLUID == null || FLUID_EXECUTE == null
                || TANK_GET_FLUID_IN_TANK == null || TANK_FILL_INTERNAL == null || FLUID_STACK_GET_AMOUNT == null) {
            logOnce("boiler-hooks-missing", "steam boost disabled: boiler hooks missing");
            return true; // 拿不到句柄：不加速，也不让锅炉退回烧煤 ×N
        }
        if (((Number) GET_CURRENT_TEMPERATURE.invoke(machine)).intValue() < 100) {
            return true; // 温度不够，原版本来就不产汽
        }
        Object waterTank = WATER_TANK.get(machine);
        Object steamTank = STEAM_TANK.get(machine);
        if (waterTank == null || steamTank == null) {
            return true;
        }
        Object water = TANK_GET_FLUID_IN_TANK.invoke(waterTank, 0);
        if (water == null || ((Number) FLUID_STACK_GET_AMOUNT.invoke(water)).intValue() <= 0) {
            return true; // 没水不凭空产汽
        }
        long total = ((Number) GET_TOTAL_STEAM_OUTPUT.invoke(machine)).longValue();
        int perTick = (int) (total / 10L);
        if (perTick <= 0) {
            return true;
        }
        Object steam = MATERIAL_GET_FLUID.invoke(STEAM_MATERIAL, perTick);
        if (steam != null) {
            TANK_FILL_INTERNAL.invoke(steamTank, steam, FLUID_EXECUTE);
        }
        logOnce("steam-boost:" + machine.getClass().getName(),
                "steam boost active for " + machine.getClass().getName() + " (fuel and water kept at 1x)");
        return true;
    }

    private static boolean invokeBoolean(Map<Class<?>, Object> cache, Object machine, String name) {
        Class<?> type = machine.getClass();
        Object cached = cache.get(type);
        if (cached == null) {
            Method method = findMethod(type, name);
            Object created = method != null && method.getParameterCount() == 0
                    && method.getReturnType() == boolean.class ? method : UNSUPPORTED;
            Object raced = cache.putIfAbsent(type, created);
            cached = raced != null ? raced : created;
        }
        if (cached == UNSUPPORTED) {
            return false;
        }
        try {
            return (Boolean) ((Method) cached).invoke(machine);
        } catch (Throwable failure) {
            return false;
        }
    }

    /**
     * 吃蒸汽做配方的机器（不含蒸汽矿机）：蒸汽由 SteamEnergyRecipeHandler 顶替配方的 EU tick 输入消耗，
     * 所以只推进度就能让蒸汽消耗保持 1x。
     */
    private static boolean isSteamProcessor(Object machine) {
        if (STEAM_PARALLEL_MULTIBLOCK != null && STEAM_PARALLEL_MULTIBLOCK.isInstance(machine)) {
            return true;
        }
        return STEAM_MACHINE != null && STEAM_MACHINE.isInstance(machine)
                && (STEAM_MINER == null || !STEAM_MINER.isInstance(machine));
    }

    /** 单方块机器在 TieredEnergyMachine、多方块在 WorkableElectricMultiblockMachine，字段都叫 energyContainer。 */
    private static boolean hasEnergyContainer(Object machine) {
        Class<?> type = machine.getClass();
        Object cached = CONTAINER_FIELD_CACHE.get(type);
        if (cached == null) {
            Field field = findField(type, "energyContainer");
            Object created = field == null ? UNSUPPORTED : field;
            Object raced = CONTAINER_FIELD_CACHE.putIfAbsent(type, created);
            cached = raced != null ? raced : created;
        }
        if (cached == UNSUPPORTED) {
            return false;
        }
        try {
            return ((Field) cached).get(machine) != null;
        } catch (Throwable failure) {
            return false;
        }
    }

    private static boolean hasTick(Object recipe) {
        try {
            Method method = findMethod(recipe.getClass(), "hasTick");
            return method != null && (Boolean) method.invoke(recipe);
        } catch (Throwable failure) {
            return false;
        }
    }

    private static boolean isSuccess(Object result) {
        if (result == null) {
            return false;
        }
        try {
            Method method = findMethod(result.getClass(), "isSuccess");
            return method != null && (Boolean) method.invoke(result);
        } catch (Throwable failure) {
            return false;
        }
    }

    private static MachineMeta machineMeta(Class<?> machineClass) {
        Object cached = GET_LOGIC_CACHE.get(machineClass);
        if (cached == null) {
            Method method = findMethod(machineClass, "getRecipeLogic");
            Object created = method == null || method.getParameterCount() != 0 ? UNSUPPORTED : new MachineMeta(method);
            Object raced = GET_LOGIC_CACHE.putIfAbsent(machineClass, created);
            cached = raced != null ? raced : created;
            if (cached == UNSUPPORTED) {
                logOnce("no-get-logic:" + machineClass.getName(), "no getRecipeLogic on " + machineClass.getName());
            }
        }
        return cached == UNSUPPORTED ? null : (MachineMeta) cached;
    }

    private static LogicAccess logicAccess(Class<?> logicClass) {
        Object cached = LOGIC_CACHE.get(logicClass);
        if (cached == null) {
            LogicAccess created = LogicAccess.create(logicClass);
            Object raced = LOGIC_CACHE.putIfAbsent(logicClass, created == null ? UNSUPPORTED : created);
            cached = raced != null ? raced : (created == null ? UNSUPPORTED : created);
        }
        return cached == UNSUPPORTED ? null : (LogicAccess) cached;
    }

    private static void logOnce(String key, String message) {
        try {
            if (LOGGED.add(key)) {
                LOGGER.info("[Torcherino-GTCE] {}", message);
            }
        } catch (Throwable ignored) {
            // never let diagnostics break ticking
        }
    }

    private static Class<?> loadClass(String name) {
        try {
            return Class.forName(name);
        } catch (Throwable missing) {
            return null;
        }
    }

    private static Object enumConstant(Class<?> type, String name) {
        if (type == null) {
            return null;
        }
        try {
            return type.getField(name).get(null);
        } catch (Throwable missing) {
            return null;
        }
    }

    private static Method findMethod(Class<?> type, String name) {
        if (type == null) {
            return null;
        }
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(name)) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                } catch (Throwable failure) {
                    return null;
                }
                return method;
            }
        }
        return null;
    }

    private static Method findStaticMethod(Class<?> type, String name, int parameterCount) {
        if (type == null) {
            return null;
        }
        for (Method method : type.getDeclaredMethods()) {
            if (!method.getName().equals(name) || method.getParameterCount() != parameterCount) {
                continue;
            }
            try {
                method.setAccessible(true);
            } catch (Throwable failure) {
                return null;
            }
            return method;
        }
        return null;
    }

    private static Method findMethodWithParams(Class<?> type, String name, Class<?>... parameterTypes) {
        if (type == null) {
            return null;
        }
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Method method = current.getDeclaredMethod(name, parameterTypes);
                method.setAccessible(true);
                return method;
            } catch (NoSuchMethodException ignored) {
                // continue up the hierarchy
            } catch (Throwable failure) {
                return null;
            }
        }
        return null;
    }

    private static Method findMethodByNameAndArity(Class<?> type, String name, int arity) {
        if (type == null) {
            return null;
        }
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if (!method.getName().equals(name) || method.getParameterCount() != arity) {
                    continue;
                }
                try {
                    method.setAccessible(true);
                } catch (Throwable failure) {
                    return null;
                }
                return method;
            }
        }
        return null;
    }

    private static Object staticFieldValue(Class<?> type, String name) {
        if (type == null) {
            return null;
        }
        try {
            return type.getField(name).get(null);
        } catch (Throwable missing) {
            return null;
        }
    }

    private static Field findField(Class<?> type, String name) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                // continue up the hierarchy
            } catch (Throwable failure) {
                return null;
            }
        }
        return null;
    }

    private static final class MachineMeta {
        final Method getRecipeLogic;

        MachineMeta(Method getRecipeLogic) {
            this.getRecipeLogic = getRecipeLogic;
        }
    }

    /** 每个 RecipeLogic 子类解析一次的方法句柄。 */
    private static final class LogicAccess {
        final Method isWorking;
        final Method getProgress;
        final Method setProgress;
        final Method getMaxProgress;
        final Method getLastRecipe;
        final Method handleTickRecipeIO;
        /** handleRecipeWorking() 未被具体类覆盖时，才是标准的每 tick 推进。 */
        final boolean standardProgress;
        final boolean batchSafe;
        volatile boolean advanceLogged;

        private LogicAccess(Method isWorking, Method getProgress, Method setProgress, Method getMaxProgress,
                            Method getLastRecipe, Method handleTickRecipeIO, boolean standardProgress) {
            this.isWorking = isWorking;
            this.getProgress = getProgress;
            this.setProgress = setProgress;
            this.getMaxProgress = getMaxProgress;
            this.getLastRecipe = getLastRecipe;
            this.handleTickRecipeIO = handleTickRecipeIO;
            this.standardProgress = standardProgress;
            // 附属模组覆写进度访问时，逐次调用以保留其副作用。
            this.batchSafe = standardProgress && RECIPE_LOGIC_NAME.equals(isWorking.getDeclaringClass().getName())
                    && getProgress.getDeclaringClass() == RECIPE_LOGIC
                    && setProgress.getDeclaringClass() == RECIPE_LOGIC
                    && getMaxProgress.getDeclaringClass() == RECIPE_LOGIC;
        }

        static LogicAccess create(Class<?> logicClass) {
            try {
                Method isWorking = findMethod(logicClass, "isWorking");
                Method getProgress = findMethod(logicClass, "getProgress");
                Method setProgress = findMethod(logicClass, "setProgress");
                Method getMaxProgress = findMethod(logicClass, "getMaxProgress");
                Method getLastRecipe = findMethod(logicClass, "getLastRecipe");
                Method handleTickRecipeIO = findMethod(logicClass, "handleTickRecipeIO");
                Method handleRecipeWorking = findMethod(logicClass, "handleRecipeWorking");
                if (isWorking == null || getProgress == null || setProgress == null || getMaxProgress == null) {
                    return null;
                }
                boolean standardProgress = handleRecipeWorking == null
                        || RECIPE_LOGIC_NAME.equals(handleRecipeWorking.getDeclaringClass().getName());
                return new LogicAccess(isWorking, getProgress, setProgress, getMaxProgress,
                        getLastRecipe, handleTickRecipeIO, standardProgress);
            } catch (Throwable failure) {
                return null;
            }
        }

        boolean isWorking(Object logic) throws Exception {
            return (Boolean) isWorking.invoke(logic);
        }

        int getProgress(Object logic) throws Exception {
            return (Integer) getProgress.invoke(logic);
        }

        void setProgress(Object logic, int value) throws Exception {
            setProgress.invoke(logic, value);
        }

        int getMaxProgress(Object logic) throws Exception {
            return (Integer) getMaxProgress.invoke(logic);
        }

        Object getLastRecipe(Object logic) throws Exception {
            return getLastRecipe.invoke(logic);
        }
    }
}
