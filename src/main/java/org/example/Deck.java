package org.example;

import org.example.Card;

import java.util.*;

public class Deck{
    private final List<Card> cardList = new LinkedList<>();

    Deck(){
        for(Suit s:Suit.values()){
            for(Rank r:Rank.values()){
                cardList.add(new Card(s, r));
            }
        }
    }

    public int getSize(){
        return cardList.size();
    }
    public boolean isEmpty(){
        return getSize() == 0;
    }

    public void shuffle(Random seed){
        Collections.shuffle(cardList, seed);
    }

    public Card getCard(){
        if(isEmpty()){
            throw new NoSuchElementException("Deck is empty");
        }
        return cardList.removeFirst();
    }

}