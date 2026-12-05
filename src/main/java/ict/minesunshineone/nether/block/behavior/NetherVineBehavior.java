package ict.minesunshineone.nether.block.behavior;

import ict.minesunshineone.addons.block.FruitVineBehavior;
import net.momirealms.craftengine.core.block.*;
import net.momirealms.craftengine.core.util.Direction;

public final class NetherVineBehavior extends FruitVineBehavior {
    public static final Profile TWISTING=new Profile("kaleidoscope_nether:twisting_cave_vines","kaleidoscope_nether:twisting_cave_vines_plant","kaleidoscope_nether:warped_fruit",Direction.UP,false);
    public static final Profile WEEPING=new Profile("kaleidoscope_nether:weeping_cave_vines","kaleidoscope_nether:weeping_cave_vines_plant","kaleidoscope_nether:crimson_fruit",Direction.DOWN,false);
    public NetherVineBehavior(BlockDefinition block,boolean head,Profile profile){super(block,head,profile);}
    public static NetherVineBehavior from(ImmutableBlockState state){return state==null?null:state.behavior().getFirst(NetherVineBehavior.class);}
}
