package ict.minesunshineone.nether.block.behavior;

import net.kaleidoscope.lib.block.FruitVineBehavior;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.util.Direction;

public final class NetherVineBehavior extends FruitVineBehavior {
    public static final Profile TWISTING=new Profile("kaleidoscope_nether:twisting_cave_vines","kaleidoscope_nether:twisting_cave_vines_plant","kaleidoscope_nether:warped_fruit",Direction.UP,false);
    public static final Profile WEEPING=new Profile("kaleidoscope_nether:weeping_cave_vines","kaleidoscope_nether:weeping_cave_vines_plant","kaleidoscope_nether:crimson_fruit",Direction.DOWN,false);
    public NetherVineBehavior(BlockDefinition block,boolean head,Profile profile){super(block,head,profile);}

    // Only the growing tip has transparent rows at its free end; stems must stay connected.
    public static double[][] outline(Profile profile, boolean head, ImmutableBlockState state) {
        if (profile == TWISTING) {
            return new double[][]{{4, 0, 4, 12, head ? 15 : 16, 12}};
        }
        int bottom = 0;
        if (head) {
            bottom = state.get(state.<Boolean>getProperty("berries")) ? 5 : 9;
        }
        return new double[][]{{0, bottom, 0, 16, 16, 16}};
    }

    public static NetherVineBehavior from(ImmutableBlockState state){return state==null?null:state.behavior().getFirst(NetherVineBehavior.class);}
}
