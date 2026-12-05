package ict.minesunshineone.nether.ui;

import ict.minesunshineone.addons.ui.RecipeGuide;
import ict.minesunshineone.addons.util.SourceItems;
import ict.minesunshineone.nether.recipe.StarDustRecipes;
import java.util.*;
import java.util.stream.Collectors;

public final class NetherRecipeGuide {
    private NetherRecipeGuide(){}
    public static List<RecipeGuide.Entry> entries(StarDustRecipes recipes){
        var views=new ArrayList<RecipeGuide.Entry>();
        recipes.recipes().forEach((id,recipe)->{
            var inputs=recipe.inputs().stream().filter(key->SourceItems.create(key,1)!=null).collect(Collectors.toSet());
            if(!inputs.isEmpty())views.add(new RecipeGuide.Entry(id.asString(),"星尘转换",
                    List.of(new RecipeGuide.Ingredient(Set.of("kaleidoscope_nether:star_dust"),1),new RecipeGuide.Ingredient(inputs,1)),recipe.result(),recipe.count(),
                    List.of("背包中右键：星尘放在光标或物品栏均可","每次消耗1份星尘和1份原料","成品数量："+recipe.count())));
        });
        return List.copyOf(views);
    }
}
