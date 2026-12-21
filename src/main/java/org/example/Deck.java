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
    /**
     * Возвращает текущее количество оставшихся карт в колоде.
     *
     * @return количество карт в колоде
     */

    public int getSize(){
        return cardList.size();
    }


    /**
     * Проверяет, пуста ли колода.
     *
     * @return {@code true}, если в колоде не осталось ни одной карты, иначе {@code false}
     */

    public boolean isEmpty(){
        return getSize() == 0;
    }

    /**
     * Извлекает и возвращает верхнюю карту из колоды.
     *
     * @return верхняя карта {@link Card} из колоды
     * @throws NoSuchElementException если колода пуста
     */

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