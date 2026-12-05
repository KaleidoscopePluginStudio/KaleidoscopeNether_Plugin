package ict.minesunshineone.nether.plugin;

import ict.minesunshineone.kaleidoscope.worldgen.SourceFeatureDecoration;
import ict.minesunshineone.kaleidoscope.worldgen.SourceFeatureDecoration.Profile;

import ict.minesunshineone.addons.plugin.BinaryAddonPlugin;
import ict.minesunshineone.nether.recipe.StarDustRecipes;
import ict.minesunshineone.nether.item.StarDustListener;
import ict.minesunshineone.nether.item.NetherFoodListener;
import ict.minesunshineone.nether.effect.NetherEffects;
import ict.minesunshineone.nether.effect.NetherEffectHooks;
import ict.minesunshineone.nether.block.behavior.SoulCropBehavior;

public final class KaleidoscopeNetherPlugin extends BinaryAddonPlugin implements java.util.function.Function<String, Object> {
    @Override public Object apply(String name) {
        if ("ictStarBlessingQuery".equals(name)) {
            if (!isEnabled() || effects == null) return null;
            java.util.function.Predicate<org.bukkit.entity.LivingEntity> query = effects::starBlessed;
            return query;
        }
        if("ictNetherNativeArmor".equals(name))return ictNetherArmor();
        if("ictNetherFoodRestore".equals(name))return isEnabled()?foodRestore:null;
        if("ictWalker".equals(name))return isEnabled()&&walker!=null&&walker.active()?walkerCallback:null;
        if("ictBlowgunScope".equals(name))return isEnabled()?blowgunScope:null;
        if("ictBlowgunPower".equals(name))return isEnabled()?blowgunPower:null;
        if("ictNetherNativeSpeed".equals(name))return isEnabled()&&effects!=null&&effects.speedNeeded()?nativeSpeedCallback:null;
        if("ictSoulPepperBurn".equals(name))return isEnabled()?pepperFinish:null;
        if("ictBlazeHeartTick".equals(name))return isEnabled()?heartTick:null;
        if("ictBlazeHeartHit".equals(name))return isEnabled()?heartHit:null;
        if("ictBlazeHeartSkipEntityHit".equals(name))return isEnabled()?heartSkipEntity:null;
        return nativeCallback(name);
    }
    private StarDustRecipes stars;
    private SourceFeatureDecoration plantDecoration;
    private ict.minesunshineone.addons.recipe.ConditionalCraftingRecipes conditionalCrafting;
    private NetherFoodListener foods;
    private ict.minesunshineone.nether.item.NetherFoodHooks foodHooks;
    private java.util.function.Function<Object,java.util.function.UnaryOperator<Object>> foodRestore;
    private ict.minesunshineone.addons.item.WalkerEnchantments walker;
    private java.util.function.BiFunction<Object,Object,Object> walkerCallback;
    private ict.minesunshineone.nether.item.BlowgunHooks blowgun;
    private java.util.function.Function<Object,AutoCloseable> blowgunScope;
    private java.util.function.IntFunction<Float> blowgunPower;
    private ict.minesunshineone.nether.item.PoisonPotions potions;
    @Override protected void onConsumed(org.bukkit.entity.LivingEntity actor,org.bukkit.inventory.ItemStack food){if(potions!=null)potions.consumed(actor,food);}
    @Override protected void onAfterConsumed(org.bukkit.entity.LivingEntity actor,org.bukkit.inventory.ItemStack food){if(foods!=null)foods.committed(actor,food);}
    @Override public void reloadConfig(){super.reloadConfig();if(foods!=null)foods.reload();}
    private NetherEffects effects;
    private NetherEffectHooks effectHooks;
    private ict.minesunshineone.addons.block.StateBlockShape poisonShape;
    private ict.minesunshineone.addons.block.StateBlockShape pepperShape;
    private ict.minesunshineone.nether.item.SoulPepperHook pepperHook;
    private ict.minesunshineone.nether.item.GhastPendantListener pendant;
    private ict.minesunshineone.nether.item.BlazeHeartHooks heartHooks;
    private java.util.function.Consumer<Object> heartTick;
    private java.util.function.BiPredicate<Object,Object> heartHit;
    private java.util.function.Predicate<Object> heartSkipEntity;
    private final java.util.List<ict.minesunshineone.addons.block.StateBlockShape> vineShapes=new java.util.ArrayList<>();
    private java.util.function.BiConsumer<Object,Object> pepperFinish;
    private java.util.function.Function<Object[], Float> armorCallback;
    private java.util.function.Function<org.bukkit.entity.LivingEntity, Float> speedCallback;
    private java.util.function.Function<Object, Float> nativeSpeedCallback;
    @Override public NetherEffects effects() { return effects; }
    public java.util.function.Function<Object[], Float> ictNetherArmor() { return isEnabled() && effects != null && effects.armorNeeded() ? armorCallback : null; }
    public java.util.function.Function<org.bukkit.entity.LivingEntity, Float> ictNetherSpeed() { return isEnabled() && effects != null && effects.speedNeeded() ? speedCallback : null; }
    public String namespace() { return "kaleidoscope_nether"; }
    public String command() { return "kn"; }
    public StarDustRecipes stars() { return stars; }
    @Override public void onEnable() {
        super.onEnable();
        plantDecoration = new SourceFeatureDecoration(getClassLoader(), java.util.List.of(
                new Profile("kaleidoscope_nether:poisonous_fruit", "UNDERGROUND_DECORATION", 0),
                new Profile("kaleidoscope_nether:twisting_cave_vines", "VEGETAL_DECORATION", 0),
                new Profile("kaleidoscope_nether:weeping_cave_vines", "VEGETAL_DECORATION", 1)));
        getServer().getPluginManager().registerEvents(plantDecoration, this);
        effects = new NetherEffects(this); armorCallback = effects::armor; speedCallback = effects::speed;
        net.momirealms.craftengine.core.item.recipe.predicate.DataComponentPredicates.register(net.momirealms.craftengine.core.util.Key.of("kaleidoscope_nether:base_potion"),section->{
            var predicate=new com.google.gson.JsonObject();predicate.addProperty("potions",section.getNonNullIdentifier("potion").asString());
            return net.momirealms.craftengine.core.plugin.CraftEngine.instance().recipeManager().parsePotionContentsPredicate(predicate);
        });
        walker=new ict.minesunshineone.addons.item.WalkerEnchantments(this,true);walkerCallback=walker::modify;getServer().getPluginManager().registerEvents(walker,this);
        blowgun=new ict.minesunshineone.nether.item.BlowgunHooks();blowgunScope=blowgun::scope;blowgunPower=blowgun::power;
        potions=new ict.minesunshineone.nether.item.PoisonPotions(this);getServer().getPluginManager().registerEvents(potions,this);potions.start();
        var heart=new ict.minesunshineone.nether.item.BlazeHeartBehavior();heartTick=heart::tick;heartHit=heart::hit;heartSkipEntity=heart::skipEntityHit;
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(net.momirealms.craftengine.core.util.Key.of(ict.minesunshineone.nether.item.BlazeHeartBehavior.ID),(pack,path,id,section)->heart);
        heartHooks=new ict.minesunshineone.nether.item.BlazeHeartHooks();
        for(var profile:java.util.List.of(ict.minesunshineone.nether.block.behavior.NetherVineBehavior.TWISTING,ict.minesunshineone.nether.block.behavior.NetherVineBehavior.WEEPING)) {
            for(String id:java.util.List.of(profile.head(),profile.body())) {
                net.momirealms.craftengine.core.block.behavior.BlockBehaviors.register(net.momirealms.craftengine.core.util.Key.of(id),(block,section)->new ict.minesunshineone.nether.block.behavior.NetherVineBehavior(block,id.equals(profile.head()),profile));
                var shape=new ict.minesunshineone.addons.block.StateBlockShape(id,state->profile==ict.minesunshineone.nether.block.behavior.NetherVineBehavior.TWISTING?new double[][]{{4,0,4,12,16,12}}:new double[][]{{0,0,0,16,16,16}},false);
                vineShapes.add(shape);getServer().getPluginManager().registerEvents(shape,this);shape.bind();
            }
            net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(net.momirealms.craftengine.core.util.Key.of(profile.head()),(pack,path,id,section)->new ict.minesunshineone.addons.item.GuardedBlockItemBehavior(net.momirealms.craftengine.core.util.Key.of(profile.fruit()),net.momirealms.craftengine.core.util.Key.of(profile.head())));
        }
        pendant=new ict.minesunshineone.nether.item.GhastPendantListener(this);getServer().getPluginManager().registerEvents(pendant,this);pendant.start();
        for(String id:java.util.List.of(SoulCropBehavior.POISON,SoulCropBehavior.PEPPER))net.momirealms.craftengine.core.block.behavior.BlockBehaviors.register(net.momirealms.craftengine.core.util.Key.of(id),(block,config)->new SoulCropBehavior(block,config,this));
        poisonShape=new ict.minesunshineone.addons.block.StateBlockShape(SoulCropBehavior.POISON,state->new double[][]{{0,0,0,16,(state.get(state.<Integer>getProperty("age"))+1)*2,16}},false);
        pepperShape=new ict.minesunshineone.addons.block.StateBlockShape(SoulCropBehavior.PEPPER,state->new double[][]{{0,0,0,16,(state.get(state.<Integer>getProperty("age"))+1)*2,16}},false);
        getServer().getPluginManager().registerEvents(poisonShape,this);
        getServer().getPluginManager().registerEvents(pepperShape,this);
        if(getServer().getPluginManager().isPluginEnabled("KaleidoscopeCookeryPlugin"))getServer().getPluginManager().registerEvents(new ict.minesunshineone.nether.block.SoulCropSickleListener(),this);
        pepperFinish=(stack,actor)->{
            if(!ict.minesunshineone.addons.util.SourceItems.id(net.momirealms.craftengine.bukkit.util.ItemStackUtils.asCraftMirror(stack)).equals(SoulCropBehavior.PEPPER))return;
            var living=net.momirealms.craftengine.proxy.minecraft.world.entity.EntityProxy.INSTANCE.getBukkitEntity(actor);
            if(living instanceof org.bukkit.entity.LivingEntity entity&&org.bukkit.Bukkit.isOwnedByCurrentRegion(entity)&&entity.isValid()&&!entity.isDead())entity.damage(4,org.bukkit.damage.DamageSource.builder(org.bukkit.damage.DamageType.MAGIC).build());
        };
        pepperHook=new ict.minesunshineone.nether.item.SoulPepperHook();
        nativeSpeedCallback = effects::nativeSpeed;
        effectHooks = new NetherEffectHooks(); effects.start();
        stars = new StarDustRecipes(); registerParser(stars);
        conditionalCrafting=new ict.minesunshineone.addons.recipe.ConditionalCraftingRecipes(net.momirealms.craftengine.core.util.Key.of("kaleidoscope_nether:conditional_crafting"),"nether conditional crafting");registerParser(conditionalCrafting);getServer().getPluginManager().registerEvents(conditionalCrafting,this);
        registerRecipeGuide(()->ict.minesunshineone.nether.ui.NetherRecipeGuide.entries(stars));
        var bootUpgrades=new ict.minesunshineone.nether.recipe.BootUpgradeRecipes();registerParser(bootUpgrades);getServer().getPluginManager().registerEvents(new ict.minesunshineone.nether.item.BootAnvilListener(bootUpgrades),this);
        getServer().getPluginManager().registerEvents(new StarDustListener(this), this);
        foods=new NetherFoodListener(this);foodRestore=foods::restore;foodHooks=new ict.minesunshineone.nether.item.NetherFoodHooks();
        getServer().getPluginManager().registerEvents(foods,this);
        net.momirealms.craftengine.core.item.behavior.ItemBehaviors.register(net.momirealms.craftengine.core.util.Key.of("kaleidoscope_nether:everlasting_food"),(pack,path,item,section)->foods);
    }
    @Override public void onDisable(){try{if(plantDecoration!=null)plantDecoration.close();}finally{try{if(conditionalCrafting!=null)conditionalCrafting.close();}finally{closeFoodHooks();}}}
    private void closeFoodHooks(){try{if(foodHooks!=null)foodHooks.close();}finally{foodRestore=null;try{if(walker!=null)walker.close();}finally{walkerCallback=null;try{if(potions!=null)potions.close();}finally{try{if(blowgun!=null)blowgun.close();}finally{blowgunScope=null;blowgunPower=null;closeProjectiles();}}}}}
    private void closeProjectiles() { try { if(heartHooks!=null)heartHooks.close(); } finally { heartTick=null;heartHit=null;heartSkipEntity=null;try { vineShapes.forEach(ict.minesunshineone.addons.block.StateBlockShape::close);vineShapes.clear(); } finally { closeItems(); } } }
    private void closeItems() { try { if(pendant!=null)pendant.close(); } finally { try { if(pepperHook!=null)pepperHook.close(); } finally { try { if(pepperShape!=null)pepperShape.close(); } finally { try { if(poisonShape!=null)poisonShape.close(); } finally { try { if (effectHooks != null) effectHooks.close(); } finally { super.onDisable(); } } } } } }
}
