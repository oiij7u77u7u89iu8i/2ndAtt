package org.example;

import java.util.*;

/**
 * Умный бот: отслеживает выход Q♠, избегает опасных мастей и старается не брать штрафные взятки.
 */
public class SmartTrackerBotStrategy implements BotStrategy {

    @Override
    public String getName() {
        return "SmartTrackerBot";
    }

    @Override
    public List<Card> chooseCardsToPass(Player bot, HeartsGame game, CardTracker tracker) {
        List<Card> hand = new ArrayList<>(bot.getPlayerCardList());
        hand.sort(Comparator.comparingInt(this::evaluateCardDanger).reversed());
        return hand.subList(0, 3);
    }

    @Override
    public Card chooseCardToPlay(Player bot, HeartsGame game, List<Card> validMoves, CardTracker tracker) {
        List<Card> trick = game.getCurrentTrickCards();
        List<Card> hand = bot.getPlayerCardList();

        // 1. Первый ход во взятке
        if (trick.isEmpty()) {
            return validMoves.stream()
                    .min(Comparator.comparingInt(c -> evaluateLeadRisk(c, hand, tracker)))
                    .orElse(validMoves.get(0));
        }

        Card leadCard = trick.get(0);
        Suit leadSuit = leadCard.suit();
        int maxLeadRank = trick.stream()
                .filter(c -> c.suit() == leadSuit)
                .mapToInt(c -> c.rank().getValue())
                .max()
                .orElse(0);

        boolean trickHasPenalty = trick.stream()
                .anyMatch(c -> c.suit() == Suit.HEARTS || (c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN));

        boolean canFollowSuit = validMoves.stream().anyMatch(c -> c.suit() == leadSuit);

        // 2. Поддержка масти захода
        if (canFollowSuit) {
            Optional<Card> safeUnderplay = validMoves.stream()
                    .filter(c -> c.rank().getValue() < maxLeadRank)
                    .max(Comparator.comparingInt(c -> c.rank().getValue()));

            if (safeUnderplay.isPresent()) {
                return safeUnderplay.get();
            }

            if (!trickHasPenalty && trick.size() == 3) {
                return validMoves.stream()
                        .filter(c -> !(c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN))
                        .max(Comparator.comparingInt(c -> c.rank().getValue()))
                        .orElse(validMoves.get(0));
            }

            return validMoves.stream()
                    .min(Comparator.comparingInt(c -> (c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN) ? 1000 : c.rank().getValue()))
                    .orElse(validMoves.get(0));
        }

        // 3. Сброс при отсутствии масти — избавляемся от самой опасной карты
        return validMoves.stream()
                .max(Comparator.comparingInt(this::evaluateCardDanger))
                .orElse(validMoves.get(0));
    }

    private int evaluateLeadRisk(Card c, List<Card> hand, CardTracker tracker) {
        int risk = c.rank().getValue();
        if (c.suit() == Suit.SPADES && !tracker.isQueenOfSpadesOut() && c.rank().getValue() >= Rank.QUEEN.getValue()) {
            risk += 100;
        }
        if (tracker.countRemainingInSuit(c.suit(), hand) <= 2 && c.rank().getValue() >= Rank.TEN.getValue()) {
            risk += 30;
        }
        if (c.suit() == Suit.HEARTS) {
            risk += 25;
        }
        return risk;
    }

    private int evaluateCardDanger(Card c) {
        if (c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN) return 100;
        if (c.suit() == Suit.SPADES && c.rank().getValue() > Rank.QUEEN.getValue()) return 80 + c.rank().getValue();
        if (c.suit() == Suit.HEARTS) return 40 + c.rank().getValue();
        return c.rank().getValue();
    }
}
