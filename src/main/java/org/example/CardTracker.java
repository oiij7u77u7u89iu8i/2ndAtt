package org.example;

import java.util.*;

/**
 * Отслеживает вышедшие в текущем раунде карты и состояние опасных карт.
 */
public class CardTracker {
    private final Set<Card> playedCardsInRound = new HashSet<>();
    private int lastProcessedEventIndex = 0;

    public void updateFromGame(HeartsGame game) {
        List<GameEvent> log = game.getEventLog();
        for (int i = lastProcessedEventIndex; i < log.size(); i++) {
            GameEvent event = log.get(i);
            if (event.type() == EventType.ROUND_STARTED) {
                playedCardsInRound.clear();
            }
        }
        lastProcessedEventIndex = log.size();
        playedCardsInRound.addAll(game.getCurrentTrickCards().values());
    }

    public boolean isQueenOfSpadesOut() {
        return playedCardsInRound.stream()
                .anyMatch(c -> c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN);
    }

    public int countRemainingInSuit(Suit suit, List<Card> myHand) {
        long played = playedCardsInRound.stream().filter(c -> c.suit() == suit).count();
        long inHand = myHand.stream().filter(c -> c.suit() == suit).count();
        return (int) (13 - played - inHand);
    }

    public boolean isHighestRemainingInSuit(Card card, List<Card> myHand) {
        for (Rank r : Rank.values()) {
            if (r.getValue() > card.rank().getValue()) {
                Card higher = new Card(card.suit(), r);
                if (!playedCardsInRound.contains(higher) && !myHand.contains(higher)) {
                    return false;
                }
            }
        }
        return true;
    }

    public Set<Card> getPlayedCards() {
        return Collections.unmodifiableSet(playedCardsInRound);
    }
}
