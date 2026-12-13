package com.sci.torcherino;

import com.sci.torcherino.blocks.blocks.*;
import com.sci.torcherino.blocks.tiles.TileDirectedTorcherino;
import java.util.*;
import net.minecraft.block.Block;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.*;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.*;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.*;
import net.minecraft.world.World;

public final class Selector extends Item {
    Selector() {
        setRegistryName("torcherino", "selector");
        func_77655_b("torcherino.selector");
        func_77625_d(1);
    }
    @Override public void func_150895_a(CreativeTabs tab, NonNullList<ItemStack> items) {
        if (tab == CreativeTabs.field_78027_g) items.add(new ItemStack(this));
    }
    public static ITextComponent text(String key, Object... args) {
        return new TextComponentTranslation("directed.torcherino." + key, args);
    }
    public static String coords(BlockPos pos) {
        return pos.func_177958_n() + "," + pos.func_177956_o() + "," + pos.func_177952_p();
    }
    @Override public void func_77624_a(ItemStack stack, World world, List<String> lines, ITooltipFlag flag) {
        NBTTagCompound link = stack.func_179543_a("Link");
        if (link == null) lines.add(text("unbound").func_150260_c());
        else {
            lines.add(new TextComponentTranslation(link.func_74779_i("Type")).func_150260_c());
            lines.add(link.func_74762_e("Dim") + " : " + coords(BlockPos.func_177969_a(link.func_74763_f("Pos"))));
            lines.add(text("stats", link.func_74762_e("Count"), link.func_74762_e("Plus"), link.func_74762_e("Minus")).func_150260_c());
        }
        for (int i = 1; i <= 3; i++) lines.add(text("hint" + i).func_150260_c());
    }
    @Override public ActionResult<ItemStack> func_77659_a(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.func_184586_b(hand);
        if (hand != EnumHand.MAIN_HAND || !player.func_70093_af()) return new ActionResult<>(EnumActionResult.PASS, stack);
        if (!world.field_72995_K) {
            stack.func_190919_e("Link");
            player.func_146105_b(text("unbound"), true);
        }
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }
    private static void snapshot(EntityPlayer player, TileDirectedTorcherino tile) {
        NBTTagCompound link = new NBTTagCompound();
        link.func_186854_a("Id", tile.id());
        link.func_74772_a("Pos", tile.func_174877_v().func_177986_g());
        link.func_74778_a("Type", tile.func_145838_q().func_149739_a() + ".name");
        link.func_74768_a("Dim", player.field_71093_bK);
        link.func_74768_a("Count", tile.count());
        Targets.write(link, "Base", tile.targets());
        player.func_184614_ca().func_77983_a("Link", link);
    }
    private static boolean torch(Block b) {
        return b instanceof DirectedTorch || b instanceof BlockTorcherino || b instanceof BlockLanterino;
    }
    public static ITextComponent click(EntityPlayer player, BlockPos pos, boolean batch) {
        World world = player.field_70170_p;
        NBTTagCompound link = player.func_184614_ca().func_179543_a("Link");
        TileEntity clicked = world.func_175625_s(pos);
        if (clicked instanceof TileDirectedTorcherino && player.func_70093_af()) {
            TileDirectedTorcherino tile = (TileDirectedTorcherino) clicked;
            if (link != null && !Targets.read(link, "Delta").isEmpty() &&
                    (!tile.id().equals(link.func_186857_a("Confirm")) || world.func_82737_E() > link.func_74763_f("Until"))) {
                link.func_186854_a("Confirm", tile.id());
                link.func_74772_a("Until", world.func_82737_E() + 60);
                return text("confirm");
            }
            snapshot(player, tile);
            return text("linked", new TextComponentTranslation(tile.func_145838_q().func_149739_a() + ".name"), tile.count());
        }
        if (link == null) return text("unbound");
        if (link.func_74762_e("Dim") != player.field_71093_bK) return text("dimension", link.func_74762_e("Dim"));
        BlockPos origin = BlockPos.func_177969_a(link.func_74763_f("Pos"));
        if (world.func_175667_e(origin)) {
            TileEntity t = world.func_175625_s(origin);
            if (!(t instanceof TileDirectedTorcherino) || !((TileDirectedTorcherino)t).id().equals(link.func_186857_a("Id"))) return text("wrong");
        }
        BitSet base = Targets.read(link, "Base"), delta = Targets.read(link, "Delta");
        if (clicked instanceof TileDirectedTorcherino) {
            if (!origin.equals(pos) || batch) return text("wrong");
            TileDirectedTorcherino tile = (TileDirectedTorcherino) clicked;
            BitSet live = tile.targets();
            for (int i = delta.nextSetBit(0); i >= 0; i = delta.nextSetBit(i + 1)) {
                if (base.get(i)) continue;
                BlockPos target = Targets.position(origin, i);
                if (target.func_177956_o() < 0 || target.func_177956_o() >= 256 ||
                        (world.func_175667_e(target) && torch(world.func_180495_p(target).func_177230_c()))) delta.clear(i);
            }
            BitSet next = Targets.merge(live, base, delta);
            int before = live.cardinality();
            live.andNot(next);
            int minus = live.cardinality();
            tile.updateTargets(next);
            snapshot(player, tile);
            return text("sent", tile.count() - before + minus, minus, tile.count());
        }
        if (!batch && !player.func_70093_af()) return text("hint1");
        int start = Targets.index(origin, pos);
        if (start < 0) return text("far", excess(pos.func_177958_n() - origin.func_177958_n()),
                excess(pos.func_177956_o() - origin.func_177956_o()), excess(pos.func_177952_p() - origin.func_177952_p()));
        Block block = world.func_180495_p(pos).func_177230_c();
        if (torch(block) || world.func_175623_d(pos)) return text("invalid");
        link.func_82580_o("ConfirmMost");
        link.func_82580_o("ConfirmLeast");
        boolean remove = base.get(start) ^ delta.get(start), edge = false, unloaded = false;
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(pos);
        int count = 0;
        while (!queue.isEmpty() && count < 64) {
            BlockPos p = queue.remove();
            int i = Targets.index(origin, p);
            if (i < 0 || p.func_177956_o() < 0 || p.func_177956_o() >= 256) { edge = true; continue; }
            if ((base.get(i) ^ delta.get(i)) != remove) continue;
            if (!world.func_175667_e(p)) { unloaded = true; continue; }
            if (world.func_180495_p(p).func_177230_c() != block) continue;
            delta.flip(i);
            count++;
            if (batch) for (EnumFacing face : EnumFacing.values()) queue.add(p.func_177972_a(face));
        }
        Targets.write(link, "Delta", delta);
        int changed = delta.cardinality();
        delta.and(base);
        int minus = delta.cardinality();
        link.func_74768_a("Plus", changed - minus);
        link.func_74768_a("Minus", minus);
        ITextComponent result = text(remove ? "remove_n" : "add_n", count, changed - minus, minus);
        if (count == 64) result.func_150257_a(text("limit"));
        if (edge) result.func_150257_a(text("edge"));
        if (unloaded) result.func_150257_a(text("unloaded"));
        return result;
    }
    private static int excess(int distance) { return Math.max(0, Math.abs(distance) - Targets.RADIUS); }
}
