package dev.namisan.bento.entity;

import net.minecraft.util.RandomSource;

/** Four everyday replies and one rare punchline per situation. */
public enum Dialogue {
    ORCHARD("Any fresh fruit?", "How's the harvest?", "Apples in season?", "Got any carrots?", "Beetroot gang, rise up."),
    BAKERY("Any bread or pie?", "Bonjour! Fresh bread?", "A cookie, perhaps?", "Any pumpkin pie?", "I knead this."),
    PIER("Fish or steak today?", "Anything hearty?", "Got any cod?", "What's the catch?", "Cod tier loot?"),
    READ("Books or paper?", "Any spare pages?", "A new book, maybe?", "Stocking paper?", "Need lore. Urgent."),
    BISCUIT("Any cookies?", "A reading snack?", "Cookies for tea?", "Something to nibble?", "Accept all cookies?"),
    HIKE("Tools for the climb?", "Got a spare pick?", "Any torches?", "Ladders in stock?", "Y level? Yes."),
    POTATO("Baked potatoes?", "A hot spud, please?", "Any trail food?", "Potatoes today?", "Carbs for the boss fight?"),
    BLOOMS("Any flowers?", "Roses in stock?", "A little bouquet?", "Anything in bloom?", "Touch grass? I do."),
    NECTAR("A little honey?", "Honey today?", "Something sweet?", "Any bottled honey?", "Bee juice, please."),
    WOODS("Berries or mushrooms?", "Any wild berries?", "Mushroom stew?", "Forest treats today?", "Fungi among us?"),
    GEMS("Any fine gems?", "Gold for sale?", "Show me the luxuries.", "Diamonds in stock?", "Emeralds go brrr."),
    GOLD("Golden apples?", "Something exquisite?", "Any gilded fruit?", "A luxury meal?", "Golden apple arc?"),
    JUDGE("Your finest dish?", "What's your specialty?", "Impress me.", "Your best, please.", "Let the chef cook."),
    CRIT_LATE("Fine dish, too late!", "Lovely. So very late.", "Great dish. Long wait.", "Fine work, slow hands.", "Aged like fine lag."),
    CRIT_BAD("Too slow and too plain.", "Bland. Late, too.", "A long wait for this?", "Late and forgettable.", "Lag AND a skill issue."),
    CRIT_WIN("First-rate. So prompt!", "Elegant and swift!", "Fine dining, fast!", "Superb timing and taste.", "Chef speedran perfection."),
    CRIT_PLAIN("Quick, but too plain.", "Swift. A bit basic.", "Fast, yet forgettable.", "Quick. Needs more flair.", "Any% speed, zero spice."),
    LATE_FAV("My favorite, but late.", "Love it. Long wait.", "So good. So slow.", "Worth the wait... barely.", "My fave finally spawned."),
    LATE("That took a while.", "Long wait today.", "A little slow for me.", "I nearly gave up.", "I aged three updates."),
    PIE_WIN("Magnifique!", "Très bon!", "Bravo, chef!", "A baker approves!", "Oui have a winner."),
    BOOK_WIN("Perfect for reading!", "One more chapter!", "A sweet little ending.", "A page-turning snack!", "Plot twist. Delicious."),
    HIKE_WIN("Ready for the trail!", "Summit fuel!", "That'll get me uphill!", "On to the next peak!", "Stamina bar restored."),
    PIER_WIN("That hit the spot!", "Fit for a sailor!", "Now that's a meal!", "Back to the docks!", "Absolute unit of a meal."),
    GOLD_WIN("Worth every emerald!", "Exquisite taste!", "A golden delight!", "A splendid investment.", "Stonks."),
    BLOOM_WIN("Sweet as a blossom!", "Lovely nectar!", "The bees did well!", "A garden in a bottle!", "Bee tier? S tier."),
    WOODS_WIN("A woodland treat!", "Tastes like the forest!", "A rare find!", "Wild and wonderful!", "Foraging XP acquired."),
    FRUIT_WIN("Just what I wanted!", "Farm fresh!", "A fine harvest!", "Tastes like home!", "Certified crop moment."),
    FANCY("Something finer next time.", "A touch too simple.", "I fancy richer fare.", "A bit plain for me.", "Where's the premium DLC?"),
    CRAVING("Just what I craved!", "That was the one!", "Exactly my mood!", "You read my mind!", "Craving quest complete."),
    FINE("Such a fine dish!", "My compliments!", "What a treat!", "Lovely work, chef!", "Chef understood the quest."),
    FAST("Tasty and quick!", "That was fast!", "So quick! Thanks!", "Prompt and tasty!", "Zero ping service."),
    GOOD("That was good!", "Nicely done!", "Thanks for the meal!", "I'd have that again.", "Would respawn here."),
    EXTRA("Too much change!", "That's extra!", "You gave me too much.", "Count that again?", "Infinite money glitch?"),
    SHORT("Check my change!", "I'm short here!", "Some change is missing.", "That doesn't add up.", "My emeralds got nerfed."),
    QUEUE("That line took a while.", "Slow queue today.", "Finally, my turn!", "Quite a wait there.", "I grew a beard in line."),
    FOUND("Found my favorite!", "Exactly what I needed!", "What a find!", "I've been after this!", "Rare drop secured."),
    PERFECT("Perfect service!", "Flawless checkout!", "Quick and precise!", "Every emerald counted!", "Checkout speedrun PB!"),
    BOUGHT("Thanks for the goods!", "Much appreciated!", "Pleasure doing business!", "See you around!", "Inventory fullness +1."),
    FINE_ORDER("A fine choice.", "This looks promising.", "A worthy contender.", "Let's try this one.", "Chef, you're cooking."),
    PLAIN_ORDER("Anything finer?", "A simple choice today.", "I hoped for more flair.", "Looks a little plain.", "Starter gear, I see."),
    FAV_ORDER("My favorite, please!", "Oh! That one!", "My usual, please!", "Just what I came for!", "Shut up and take my gems!"),
    WAIT("Still waiting...", "Is mine nearly ready?", "Any news on my order?", "Getting hungry here.", "Is the kitchen AFK?"),
    NO_SEAT("All the seats are taken.", "No free seats?", "Full house today.", "I'll come back later.", "Chair.exe not found."),
    NO_MEAL("My food never came...", "I can't wait for food.", "I'm leaving hungry.", "Still no meal. Goodbye.", "Order lost in the void."),
    NO_QUEUE("I can't wait any longer!", "Too long in line.", "I have to go.", "I'll skip this queue.", "Queue time exceeded."),
    TILL("Thank you!", "Come again!", "All paid up!", "Have a lovely day!", "Trade offer accepted."),
    SERVE("Enjoy!", "Bon appétit!", "Here you go!", "Fresh from the counter!", "Meal successfully loaded."),
    PICKUP("Coming right up!", "On my way!", "Order up!", "Mind the tray!", "Delivery speedrun!");

    private final String[] lines;
    Dialogue(String a,String b,String c,String d,String rare) {
        lines = new String[]{a,b,c,d,rare};
    }
    public String line(int i) { return lines[i]; }
    public int index(RandomSource rng, String previous) {
        if (rng.nextInt(32)==0 && !lines[4].equals(previous)) return 4;
        int i = rng.nextInt(4);
        return lines[i].equals(previous) ? (i+1+rng.nextInt(3))%4 : i;
    }
}
