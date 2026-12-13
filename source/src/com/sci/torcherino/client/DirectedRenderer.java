package com.sci.torcherino.client;

import com.sci.torcherino.Selector;
import com.sci.torcherino.Targets;
import java.util.BitSet;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import static org.lwjgl.opengl.GL11.*;

public final class DirectedRenderer {
    private static BlockPos range;
    private static long until;
    private static int dimension;
    private NBTTagCompound cached;
    private BitSet base, delta, marked;
    static void show(long pos) {
        range = BlockPos.func_177969_a(pos);
        dimension = Minecraft.func_71410_x().field_71439_g.field_71093_bK;
        until = System.currentTimeMillis() + 5000;
    }
    @SubscribeEvent public void render(RenderWorldLastEvent event) {
        Minecraft mc = Minecraft.func_71410_x();
        Entity view = mc.func_175606_aa();
        if (view == null || mc.field_71439_g == null) return;
        boolean preview = System.currentTimeMillis() < until && dimension == mc.field_71439_g.field_71093_bK;
        ItemStack stack = mc.field_71439_g.func_184614_ca();
        NBTTagCompound link = stack.func_77973_b() instanceof Selector ? stack.func_179543_a("Link") : null;
        if (link != null && link.func_74762_e("Dim") != mc.field_71439_g.field_71093_bK) link = null;
        if (cached != link) {
            cached = link;
            if (link != null) {
                base = Targets.read(link, "Base");
                delta = Targets.read(link, "Delta");
                marked = (BitSet) base.clone();
                marked.or(delta);
            }
        }
        if (!preview && link == null) return;
        float t = event.getPartialTicks();
        glPushAttrib(GL_ALL_ATTRIB_BITS);
        glPushMatrix();
        try {
            glTranslated(-view.field_70142_S - (view.field_70165_t - view.field_70142_S) * t,
                    -view.field_70137_T - (view.field_70163_u - view.field_70137_T) * t,
                    -view.field_70136_U - (view.field_70161_v - view.field_70136_U) * t);
            glDisable(GL_TEXTURE_2D);
            glDisable(GL_LIGHTING);
            glDisable(GL_FOG);
            glDisable(GL_CULL_FACE);
            glEnable(GL_DEPTH_TEST);
            glDepthMask(false);
            glLineWidth(3.5f);
            if (preview) {
                glDepthFunc(GL_ALWAYS);
                glBegin(GL_LINES);
                glColor3f(.33f, 1, .33f);
                box(range, 64);
                glEnd();
            }
            if (link != null) {
                BlockPos origin = BlockPos.func_177969_a(link.func_74763_f("Pos"));
                glDepthFunc(mc.field_71439_g.func_70093_af() ? GL_ALWAYS : GL_LEQUAL);
                glBegin(GL_LINES);
                glColor3f(.12f, .52f, 1);
                box(origin, .003);
                for (int i = marked.nextSetBit(0); i >= 0; i = marked.nextSetBit(i + 1)) {
                    if (!delta.get(i)) glColor3f(.12f, 1, .12f);
                    else if (base.get(i)) glColor3f(1, .1f, .12f);
                    else glColor3f(1, 1, .12f);
                    box(Targets.position(origin, i), .003);
                }
                glEnd();
            }
        } finally {
            glPopMatrix();
            glPopAttrib();
        }
    }
    private static void box(BlockPos p, double r) {
        double x = p.func_177958_n() - r, y = p.func_177956_o() - r, z = p.func_177952_p() - r;
        double d = 1 + 2 * r;
        for (int i = 0; i < 4; i++) {
            double a = (i & 1) * d, b = (i >> 1) * d;
            glVertex3d(x, y+a, z+b); glVertex3d(x+d, y+a, z+b);
            glVertex3d(x+a, y, z+b); glVertex3d(x+a, y+d, z+b);
            glVertex3d(x+a, y+b, z); glVertex3d(x+a, y+b, z+d);
        }
    }
}
