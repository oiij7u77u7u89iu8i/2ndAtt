package org.example;

import java.util.ArrayList;
import java.util.List;

public class Player {
    private final String name;
    private final int id;
    private final List<Card> playerCardList = new ArrayList<>();
    private final List<Card> takenCards = new ArrayList<>();
    private int score;

    public Player(int i, String s) {
        this.id = i;
        this.name = s;
    }

    public void clearDeck() {
        playerCardList.clear();
        takenCards.clear();
    }

    public void getCard(Deck deck) {
        playerCardList.add(deck.getCard());
    }

    public List<Card> getPlayerCardList() {
        return List.copyOf(playerCardList);
    }

    public void addScore(int i) {
        this.score += i;
    }

    public int calculateRoundPenalty() {
        return takenCards.stream()
                .mapToInt(card -> {
                    if (card.suit() == Suit.HEARTS) {
                        return 1;
                    }
                    if (card.suit() == Suit.SPADES && card.rank() == Rank.QUEEN) {
                        return 13;
                    }
                    return 0;
                })
                .sum();
    }

    public String getName() {
        return name;
    }

    public void collectTrick(List<Card> currentTrickCards) {
        takenCards.addAll(currentTrickCards);
    }

    public boolean hasOnlySuit(Suit suit) {
        return !playerCardList.isEmpty()
                && playerCardList.stream().allMatch(card -> card.suit() == suit);
    }

    public boolean hasSuit(Suit leadSuit) {
        return playerCardList.stream().anyMatch(card -> card.suit() == leadSuit);
    }

    public void removeCard(Card card) {
        playerCardList.remove(card);
    }

    public void addCards(List<Card> passed) {
        playerCardList.addAll(passed);
    }

    public int getTotalScore() {
        return score;
    }

    public int getId() {
        return id;
    }
}
