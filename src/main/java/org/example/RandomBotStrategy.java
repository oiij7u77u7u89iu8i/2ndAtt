package org.example;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Базовый бот, выбирающий случайные допустимые ходы.
 */
class RandomBotStrategy implements BotStrategy {
    private final Random random;

    public RandomBotStrategy(Random random) {
        this.random = random;
    }

    @Override
    public String getName() {
        return "RandomBot";
    }

    @Override
    public List<Card> chooseCardsToPass(Player bot, HeartsGame game, CardTracker tracker) {
        List<Card> hand = new ArrayList<>(bot.getPlayerCardList());
        Collections.shuffle(hand, random);
        return hand.subList(0, 3);
    }

    @Override
    public Card chooseCardToPlay(Player bot, HeartsGame game, List<Card> validMoves, CardTracker tracker) {
        return validMoves.get(random.nextInt(validMoves.size()));
    }
}