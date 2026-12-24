package org.example;

import java.util.*;

/**
 * Интерфейс стратегии поведения бота при обмене и розыгрыше карт.
 */
public interface BotStrategy {
    String getName();

    List<Card> chooseCardsToPass(Player bot, HeartsGame game, CardTracker tracker);

    Card chooseCardToPlay(Player bot, HeartsGame game, List<Card> validMoves, CardTracker tracker);
}




