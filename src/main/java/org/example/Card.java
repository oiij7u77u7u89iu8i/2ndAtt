package org.example;

public record Card(Suit suit, Rank rank) {
    public Card(Suit suit, int i){
        this(suit, Rank.rankByValue(i));
        }
    }

    public equals
}
