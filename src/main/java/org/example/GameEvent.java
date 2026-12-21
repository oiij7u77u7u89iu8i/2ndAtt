package org.example;

public record GameEvent(EventType type, int playerIndex, Card card, String details) {


}
