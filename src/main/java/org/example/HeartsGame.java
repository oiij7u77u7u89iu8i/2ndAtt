package org.example;

import java.util.*;

public class HeartsGame {
    private static final int PLAYERCOUNT = 4;
    private final List<Player> players;
    private final Random random;
    private int roundNumber = 1;
    private GamePhase phase;
    private final Map<Integer, List<Card>> pendingPasses = new HashMap<>();
    private int currentPlayerIndex;
    private int trickNumber = 1;
    private final List<Card> currentTrickCards = new ArrayList<>();
    private boolean heartsBroken = false;
    private final List<GameEvent> eventLog = new ArrayList<>();

    public HeartsGame(List<String> playerNames, long seed) {
        if (playerNames == null || playerNames.size() != PLAYERCOUNT) {
            throw new IllegalArgumentException("Not enough or too many players");
        }
        this.players = new ArrayList<>(PLAYERCOUNT);
        for (int i = 0; i < PLAYERCOUNT; i++) {
            players.add(new Player(i, playerNames.get(i)));
        }
        this.random = new Random(seed);
        startNewRound();
    }

    private void startNewRound() {
        Deck deck = new Deck();
        deck.shuffle(random);
        for (Player player : players) {
            player.clearDeck();
        }
        pendingPasses.clear();
        currentTrickCards.clear();
        trickNumber = 1;
        heartsBroken = false;
        Card twoOfClubs = new Card(Suit.CLUBS, Rank.TWO);
        for (int i = 0; i < PLAYERCOUNT; i++) {
            for (int j = 0; j < 13; j++) {
                players.get(i).getCard(deck);
            }
            if (players.get(i).getPlayerCardList().contains(twoOfClubs)) {
                currentPlayerIndex = i;
            }
        }
        phase = (roundNumber % 4 == 0) ? GamePhase.PLAYING : GamePhase.PASSING;
        eventLog.add(new GameEvent(EventType.ROUND_STARTED, -1, null, "Start round #" + roundNumber));
    }




    /**
     * Регистрирует выбор трёх карт для передачи от указанного игрока в фазе обмена.
     * Когда все четыре игрока сделают свой выбор, карты передаются по кругу со сдвигом
     * в зависимости от номера раунда, определяется обладатель двойки треф, и игра
     * переходит в фазу розыгрыша ({@link GamePhase#PLAYING}).
     *
     * @param playerIndex индекс игрока (от 0 до 3), передающего карты
     * @param cardsToPass список из трёх уникальных карт из руки игрока
     * @return неизменяемый список новых игровых событий, возникших в результате этого действия
     * @throws IndexOutOfBoundsException если индекс игрока выходит за пределы диапазона [0, 3]
     * @throws IllegalStateException     если текущая фаза не {@link GamePhase#PASSING} или игрок уже передал карты
     * @throws IllegalArgumentException  если передано не 3 карты, среди них есть дубликаты или у игрока нет этих карт
     */

    public List<GameEvent> passCards(int playerIndex, List<Card> cardsToPass) {
        if (playerIndex < 0 || playerIndex >= PLAYERCOUNT) {
            throw new IndexOutOfBoundsException("Invalid player index: " + playerIndex);
        }
        if (phase != GamePhase.PASSING) {
            throw new IllegalStateException("Not in passing phase");
        }
        if (pendingPasses.containsKey(playerIndex)) {
            throw new IllegalStateException("Player already passed cards");
        }
        if (cardsToPass == null || cardsToPass.size() != 3 || new HashSet<>(cardsToPass).size() != 3) {
            throw new IllegalArgumentException("Must pass exactly 3 unique cards");
        }

        Player player = players.get(playerIndex);
        if (!player.getPlayerCardList().containsAll(cardsToPass)) {
            throw new IllegalArgumentException("Player does not have selected cards");
        }

        pendingPasses.put(playerIndex, List.copyOf(cardsToPass));
        int eventsStart = eventLog.size();

        if (pendingPasses.size() == PLAYERCOUNT) {
            int offset = switch ((roundNumber - 1) % 4) {
                case 0 -> 1;
                case 1 -> 3;
                case 2 -> 2;
                default -> 0;
            };
            for (int i = 0; i < PLAYERCOUNT; i++) {
                List<Card> passed = pendingPasses.get(i);
                for (Card card : passed) {
                    players.get(i).removeCard(card);
                }
                int receiverIndex = (i + offset) % PLAYERCOUNT;
                players.get(receiverIndex).addCards(passed);
            }
            pendingPasses.clear();
            phase = GamePhase.PLAYING;

            Card twoOfClubs = new Card(Suit.CLUBS, Rank.TWO);
            for (int i = 0; i < PLAYERCOUNT; i++) {
                if (players.get(i).getPlayerCardList().contains(twoOfClubs)) {
                    currentPlayerIndex = i;
                    break;
                }
            }
            eventLog.add(new GameEvent(EventType.CARDS_PASSED, -1, null, "Players passed 3 cards"));
        }

        return List.copyOf(eventLog.subList(eventsStart, eventLog.size()));
    }




    /**
     * Выполняет ход указанного игрока выбранной картой в фазе розыгрыша.
     * Проверяет соблюдение правил хода, фиксирует «пробой червей», собирает взятку
     * при наличии четырёх карт на столе и при необходимости завершает раунд или партию.
     *
     * @param playerIndex индекс игрока (от 0 до 3), совершающего ход
     * @param card        карта, которой игрок хочет походить
     * @return неизменяемый список новых игровых событий, произошедших во время хода
     * @throws IndexOutOfBoundsException если индекс игрока выходит за пределы диапазона [0, 3]
     * @throws IllegalStateException     если текущая фаза не {@link GamePhase#PLAYING} или сейчас ход другого игрока
     * @throws IllegalArgumentException  если у игрока нет указанной карты или ход нарушает правила игры
     */

    public List<GameEvent> playCard(int playerIndex, Card card) {
        if (playerIndex < 0 || playerIndex >= PLAYERCOUNT) {
            throw new IndexOutOfBoundsException("Invalid player index: " + playerIndex);
        }
        if (phase != GamePhase.PLAYING) {
            throw new IllegalStateException("Cannot play card in phase: " + phase);
        }
        if (playerIndex != currentPlayerIndex) {
            throw new IllegalStateException("Not this player's turn");
        }

        Player player = players.get(playerIndex);
        if (!player.getPlayerCardList().contains(card)) {
            throw new IllegalArgumentException("Player does not have card: " + card);
        }

        validateMove(player, card);

        int eventsStart = eventLog.size();
        player.removeCard(card);
        currentTrickCards.add(card);

        if (card.suit() == Suit.HEARTS && Suit.HEARTS != currentTrickCards.getFirst().suit()) {
            heartsBroken = true;
            eventLog.add(new GameEvent(EventType.HEARTS_BROKEN, playerIndex, card, "Hearts are broken!"));
        }

        eventLog.add(new GameEvent(EventType.CARD_PLAYED, playerIndex, card,
                player.getName() + " played " + card));

        if (currentTrickCards.size() == PLAYERCOUNT) {
            collectTrick();
        } else {
            currentPlayerIndex = (currentPlayerIndex + 1) % PLAYERCOUNT;
        }

        return List.copyOf(eventLog.subList(eventsStart, eventLog.size()));
    }




    private void validateMove(Player player, Card card) {
        Card twoOfClubs = new Card(Suit.CLUBS, Rank.TWO);

        if (trickNumber == 1 && currentTrickCards.isEmpty()) {
            if (!card.equals(twoOfClubs)) {
                throw new IllegalArgumentException("First move must be Two of Clubs");
            }
            return;
        }

        if (currentTrickCards.isEmpty()) {
            if (card.suit() == Suit.HEARTS && !heartsBroken && !player.hasOnlySuit(Suit.HEARTS)) {
                throw new IllegalArgumentException("Hearts are not broken yet");
            }
            return;
        }

        Suit leadSuit = currentTrickCards.getFirst().suit();
        if (card.suit() != leadSuit && player.hasSuit(leadSuit)) {
            throw new IllegalArgumentException("Must follow lead suit: " + leadSuit);
        }

        if (trickNumber == 1 && isPenaltyCard(card)) {
            boolean hasSafeCards = player.getPlayerCardList().stream().anyMatch(c -> !isPenaltyCard(c));
            if (hasSafeCards) {
                throw new IllegalArgumentException("Cannot drop penalty cards on first trick");
            }
        }
    }

    private void collectTrick() {
        Suit leadSuit = currentTrickCards.getFirst().suit();
        int winningPos = 0;
        int maxRank = -1;

        for (int i = 0; i < PLAYERCOUNT; i++) {
            Card c = currentTrickCards.get(i);
            if (c.suit() == leadSuit && c.rank().getValue() > maxRank) {
                maxRank = c.rank().getValue();
                winningPos = i;
            }
        }

        int firstPlayer = (currentPlayerIndex + 1) % PLAYERCOUNT;
        int winnerIndex = (firstPlayer + winningPos) % PLAYERCOUNT;

        Player winner = players.get(winnerIndex);
        winner.collectTrick(currentTrickCards);

        eventLog.add(new GameEvent(EventType.TRICK_WON, winnerIndex, currentTrickCards.get(winningPos),
                winner.getName() + " took trick #" + trickNumber));

        currentTrickCards.clear();
        currentPlayerIndex = winnerIndex;
        trickNumber++;

        if (trickNumber > 13) {
            finishRound();
        }
    }

    private void finishRound() {
        int[] penalties = new int[PLAYERCOUNT];
        int moonShooter = -1;

        for (int i = 0; i < PLAYERCOUNT; i++) {
            penalties[i] = players.get(i).calculateRoundPenalty();
            if (penalties[i] == 26) {
                moonShooter = i;
            }
        }

        if (moonShooter != -1) {
            for (int i = 0; i < PLAYERCOUNT; i++) {
                if (i != moonShooter) {
                    players.get(i).addScore(26);
                }
            }
        } else {
            for (int i = 0; i < PLAYERCOUNT; i++) {
                players.get(i).addScore(penalties[i]);
            }
        }

        eventLog.add(new GameEvent(EventType.ROUND_FINISHED, -1, null, "Round #" + roundNumber + " ended"));

        boolean limitReached = players.stream().anyMatch(p -> p.getTotalScore() >= 100);
        if (limitReached) {
            phase = GamePhase.GAME_OVER;
            Player gameWinner = players.stream()
                    .min(Comparator.comparingInt(Player::getTotalScore))
                    .orElseThrow();
            eventLog.add(new GameEvent(EventType.GAME_OVER, gameWinner.getId(), null,
                    "Winner: " + gameWinner.getName()));
        } else {
            roundNumber++;
            startNewRound();
        }
    }

    private boolean isPenaltyCard(Card card) {
        return card.suit() == Suit.HEARTS
                || (card.suit() == Suit.SPADES && card.rank() == Rank.QUEEN);
    }


    /**
     * Возвращает список допустимых карт из руки игрока, которыми разрешено походить в текущий момент.
     * Если сейчас не фаза розыгрыша или не очередь этого игрока, возвращается пустой список.
     *
     * @param playerIndex индекс игрока (от 0 до 3)
     * @return список карт, разрешённых для текущего хода по правилам «Червей»
     * @throws IndexOutOfBoundsException если индекс игрока выходит за пределы диапазона [0, 3]
     */


    public List<Card> getValidMoves(int playerIndex) {
        if (playerIndex < 0 || playerIndex >= PLAYERCOUNT) {
            throw new IndexOutOfBoundsException("Invalid player index: " + playerIndex);
        }
        if (phase != GamePhase.PLAYING || playerIndex != currentPlayerIndex) {
            return List.of();
        }
        Player player = players.get(playerIndex);
        return player.getPlayerCardList().stream()
                .filter(card -> {
                    try {
                        validateMove(player, card);
                        return true;
                    } catch (IllegalArgumentException e) {
                        return false;
                    }
                })
                .toList();
    }

    public GamePhase getPhase() {
        return phase;
    }

    public int getCurrentPlayerIndex() {
        return currentPlayerIndex;
    }
    public int getRoundNumber() {
        return roundNumber;
    }
    public List<Player> getPlayers() {
        return List.copyOf(players);
    }
    public List<Card> getCurrentTrickCards() {
        return List.copyOf(currentTrickCards);
    }
    public List<GameEvent> getEventLog() {
        return List.copyOf(eventLog);
    }
}