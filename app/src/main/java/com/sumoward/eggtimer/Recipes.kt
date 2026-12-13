package com.sumoward.eggtimer

data class EggRecipe(
    val id: String,
    val preset: Preset,
    val title: String,
    val summary: String,
    val ingredients: String,
    val steps: String,
    val featured: Boolean = false,
)

val BOILED_EGG_RECIPES: List<EggRecipe> = listOf(
    EggRecipe(
        id = "dippy-eggs-and-soldiers",
        preset = Preset.SOFT,
        title = "Dippy Eggs & Soldiers",
        summary = "The simplest breakfast of all: warm toast cut into strips for dipping straight into a runny golden yolk.",
        ingredients = "1–2 soft-boiled eggs, thick-sliced bread, generous salted butter, flaky sea salt and black pepper.",
        steps = "Toast bread until golden and spread generously with butter while hot so it melts right in and makes every bite rich and tasty. Slice into strips (\"soldiers\"), tap the top off your egg in an egg cup, season the yolk, and dip away.",
        featured = true,
    ),
    EggRecipe(
        id = "soft-egg-avocado-toast",
        preset = Preset.SOFT,
        title = "Soft Egg over Avocado Toast",
        summary = "Smashed avocado on warm toast crowned with a halved soft-boiled egg so the golden yolk becomes the sauce.",
        ingredients = "Soft-boiled egg, ripe avocado, sourdough toast, butter or olive oil, squeeze of lemon, chilli flakes, flaky salt.",
        steps = "Mash avocado with lemon juice and salt over warm buttered toast. Halve the peeled soft-boiled egg right on top and finish with pepper and chilli flakes.",
    ),
    EggRecipe(
        id = "warm-asparagus-soft-egg",
        preset = Preset.SOFT,
        title = "Warm Asparagus & Soft Egg",
        summary = "Tender green asparagus tossed in melted butter with a soft-boiled egg broken over the spears.",
        ingredients = "Soft-boiled egg, bunch of asparagus, knob of salted butter, lemon zest, shaved Parmesan (optional), salt and pepper.",
        steps = "Steam or pan-sear asparagus for 3–4 minutes, toss with butter and salt, then slice a peeled soft-boiled egg open on top so the runny yolk coats the spears.",
    ),
    EggRecipe(
        id = "ramen-jammy-eggs",
        preset = Preset.MEDIUM,
        title = "Ramen-Style Jammy Eggs",
        summary = "Halved glossy jammy eggs floating in a hot noodle bowl — or quickly marinated in soy sauce for savoury depth.",
        ingredients = "Medium-boiled eggs, hot ramen, sliced spring onions, sesame oil. Optional marinade: 2 tbsp soy sauce, 1 tbsp mirin (or a pinch of sugar), 2 tbsp water.",
        steps = "Peel and halve lengthwise over hot noodles, or soak whole peeled eggs in the soy marinade for 30 minutes to overnight.",
    ),
    EggRecipe(
        id = "jammy-egg-grain-bowl",
        preset = Preset.MEDIUM,
        title = "Jammy Egg & Herb Grain Bowl",
        summary = "Warm rice, quinoa or farro topped with greens, roasted veg and a halved jammy egg with lemony olive oil.",
        ingredients = "Medium-boiled egg, cooked grains, baby spinach or rocket, cherry tomatoes or roasted veg, olive oil, lemon, fresh herbs.",
        steps = "Pile warm grains and veg into a bowl, nestle in the halved jammy egg, and finish with olive oil, lemon juice, herbs and flaky salt.",
    ),
    EggRecipe(
        id = "jammy-egg-chilli-crisp-toast",
        preset = Preset.MEDIUM,
        title = "Buttered Toast with Jammy Egg & Chilli Crisp",
        summary = "Thick buttered toast layered with sliced jammy egg, crunchy chilli crisp and fresh chives.",
        ingredients = "Medium-boiled egg, thick-cut toast, salted butter, chilli crisp (or hot sauce), chopped chives.",
        steps = "Butter warm toast generously, lay sliced jammy egg over the top, spoon on chilli crisp and scatter with chives.",
    ),
    EggRecipe(
        id = "classic-egg-salad-sandwich",
        preset = Preset.HARD,
        title = "Classic Egg Salad Sandwich",
        summary = "Creamy, herby chopped hard-boiled eggs folded with mayonnaise, Dijon mustard and chives on soft buttered bread.",
        ingredients = "2–3 cooled hard-boiled eggs, 2 tbsp mayonnaise, 1 tsp Dijon mustard, chopped chives, salt, black pepper, soft bread and butter.",
        steps = "Peel and roughly chop the eggs, mix with mayo, mustard, chives, salt and pepper, and pile onto lightly buttered bread with crisp lettuce.",
    ),
    EggRecipe(
        id = "simple-devilled-eggs",
        preset = Preset.HARD,
        title = "Simple Devilled Eggs",
        summary = "Halved hard-boiled eggs filled with a whipped, tangy yolk mixture dusted with paprika.",
        ingredients = "4 hard-boiled eggs, 2–3 tbsp mayonnaise, 1 tsp Dijon mustard, ½ tsp lemon juice or vinegar, salt, pepper, paprika.",
        steps = "Halve peeled eggs lengthwise, mash the yolks smooth with mayo, mustard, lemon, salt and pepper, spoon back into the whites, and dust with paprika.",
    ),
    EggRecipe(
        id = "salade-nicoise",
        preset = Preset.HARD,
        title = "Salade Niçoise",
        summary = "Quartered hard-boiled eggs paired with crisp greens, baby potatoes, green beans, tomatoes, olives and vinaigrette.",
        ingredients = "Hard-boiled eggs, salad greens, boiled baby potatoes, green beans, cherry tomatoes, olives, tuna (optional), olive oil & lemon dressing.",
        steps = "Arrange greens and veg on a plate, tuck in quartered hard-boiled eggs, season well and drizzle with vinaigrette.",
    ),
)

fun recipesFor(preset: Preset): List<EggRecipe> = BOILED_EGG_RECIPES.filter { it.preset == preset }
