package org.example;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class GameTest {

    private static final List<String> DEFAULT_NAMES = List.of("P0", "P1", "P2", "P3");
    private static final long FIXED_SEED = 42L;
    private HeartsGame game;

    @BeforeEach
    void setUp() {
        game = new HeartsGame(DEFAULT_NAMES, FIXED_SEED);
    }

    // --- 1. Тесты инициализации и раздачи ---

    @Test
    @DisplayName("1. Инициализация: 4 игрока, у каждого по 13 карт, фаза PASSING")
    void testInitialDealAndPhase() {
        assertEquals(4, game.getPlayers().size());
        assertEquals(1, game.getRoundNumber());
        assertEquals(GamePhase.PASSING, game.getPhase());
        for (Player p : game.getPlayers()) {
            assertEquals(13, p.getPlayerCardList().size());
        }
    }

    @Test
    @DisplayName("2. Исключение при неверном количестве игроков или null")
    void testInvalidPlayerCountThrows() {
        assertThrows(IllegalArgumentException.class, () -> new HeartsGame(null, FIXED_SEED));
        assertThrows(IllegalArgumentException.class, () -> new HeartsGame(List.of("A", "B", "C"), FIXED_SEED));
        assertThrows(IllegalArgumentException.class, () -> new HeartsGame(List.of("A", "B", "C", "D", "E"), FIXED_SEED));
    }

    @Test
    @DisplayName("3. Исключение при обращении к несуществующему индексу игрока")
    void testInvalidPlayerIndexThrows() {
        assertThrows(IndexOutOfBoundsException.class, () -> game.getValidMoves(-1));
        assertThrows(IndexOutOfBoundsException.class, () -> game.getValidMoves(4));
        assertThrows(IndexOutOfBoundsException.class, () -> game.passCards(-1, List.of()));
        assertThrows(IndexOutOfBoundsException.class, () -> game.playCard(4, new Card(Suit.CLUBS, Rank.TWO)));
    }

    // --- 2. Тесты фазы обмена (PASSING) ---

    @Test
    @DisplayName("4. Нельзя ходить картой во время фазы обмена")
    void testPlayCardDuringPassingThrows() {
        int current = game.getCurrentPlayerIndex();
        Card card = game.getPlayers().get(current).getPlayerCardList().getFirst();
        assertThrows(IllegalStateException.class, () -> game.playCard(current, card));
    }

    @Test
    @DisplayName("5. Исключение при попытке передать не 3 карты или дубликаты")
    void testPassInvalidCardCountOrDuplicatesThrows() {
        List<Card> hand = game.getPlayers().get(0).getPlayerCardList();
        assertThrows(IllegalArgumentException.class, () -> game.passCards(0, null));
        assertThrows(IllegalArgumentException.class, () -> game.passCards(0, hand.subList(0, 2)));
        assertThrows(IllegalArgumentException.class, () -> game.passCards(0, List.of(hand.get(0), hand.get(0), hand.get(1))));
    }

    @Test
    @DisplayName("6. Исключение при попытке передать чужую карту")
    void testPassCardsNotInHandThrows() {
        List<Card> otherHand = game.getPlayers().get(1).getPlayerCardList();
        assertThrows(IllegalArgumentException.class, () -> game.passCards(0, otherHand.subList(0, 3)));
    }

    @Test
    @DisplayName("7. Исключение при повторной попытке передать карты в том же раунде")
    void testDoublePassThrows() {
        List<Card> hand = game.getPlayers().get(0).getPlayerCardList();
        game.passCards(0, hand.subList(0, 3));
        assertThrows(IllegalStateException.class, () -> game.passCards(0, hand.subList(3, 6)));
    }

    @Test
    @DisplayName("8. Успешный обмен всеми 4 игроками переводит игру в PLAYING и ставит ход на 2 треф")
    void testCompletePassingTransitionsToPlaying() {
        completePassingPhase(game);
        assertEquals(GamePhase.PLAYING, game.getPhase());

        int starter = game.getCurrentPlayerIndex();
        Card twoOfClubs = new Card(Suit.CLUBS, Rank.TWO);
        assertTrue(game.getPlayers().get(starter).getPlayerCardList().contains(twoOfClubs));
    }

    @Test
    @DisplayName("9. Нельзя вызывать passCards во время фазы розыгрыша")
    void testPassCardsDuringPlayingThrows() {
        completePassingPhase(game);
        List<Card> hand = game.getPlayers().get(0).getPlayerCardList();
        assertThrows(IllegalStateException.class, () -> game.passCards(0, hand.subList(0, 3)));
    }

    // --- 3. Тесты правил хода и граничных ситуаций (PLAYING) ---

    @Test
    @DisplayName("10. Первый ход в раунде обязан быть двойкой треф")
    void testFirstMoveMustBeTwoOfClubs() {
        completePassingPhase(game);
        int starter = game.getCurrentPlayerIndex();
        List<Card> valid = game.getValidMoves(starter);

        assertEquals(1, valid.size());
        assertEquals(new Card(Suit.CLUBS, Rank.TWO), valid.getFirst());

        Card notTwoOfClubs = game.getPlayers().get(starter).getPlayerCardList().stream()
                .filter(c -> !c.equals(new Card(Suit.CLUBS, Rank.TWO)))
                .findFirst()
                .orElseThrow();

        assertThrows(IllegalArgumentException.class, () -> game.playCard(starter, notTwoOfClubs));
    }

    @Test
    @DisplayName("11. Исключение при попытке походить вне очереди")
    void testPlayOutOfTurnThrows() {
        completePassingPhase(game);
        int starter = game.getCurrentPlayerIndex();
        int wrongPlayer = (starter + 1) % 4;
        Card card = game.getPlayers().get(wrongPlayer).getPlayerCardList().getFirst();

        assertThrows(IllegalStateException.class, () -> game.playCard(wrongPlayer, card));
    }

    @Test
    @DisplayName("12. Исключение при попытке походить картой, которой нет на руке")
    void testPlayCardNotOwnedThrows() {
        completePassingPhase(game);
        int starter = game.getCurrentPlayerIndex();
        int other = (starter + 1) % 4;
        Card foreignCard = game.getPlayers().get(other).getPlayerCardList().getFirst();

        assertThrows(IllegalArgumentException.class, () -> game.playCard(starter, foreignCard));
    }

    @Test
    @DisplayName("13. Обязательный ход в масть захода (нельзя сбросить другую масть, если есть масть захода)")
    void testMustFollowLeadSuit() {
        completePassingPhase(game);
        int starter = game.getCurrentPlayerIndex();
        game.playCard(starter, new Card(Suit.CLUBS, Rank.TWO));

        int next = game.getCurrentPlayerIndex();
        Player nextPlayer = game.getPlayers().get(next);
        boolean hasClubs = nextPlayer.getPlayerCardList().stream().anyMatch(c -> c.suit() == Suit.CLUBS);
        Card nonClub = nextPlayer.getPlayerCardList().stream()
                .filter(c -> c.suit() != Suit.CLUBS)
                .findFirst()
                .orElse(null);

        if (hasClubs && nonClub != null) {
            assertThrows(IllegalArgumentException.class, () -> game.playCard(next, nonClub));
        }
    }

    @Test
    @DisplayName("14. Запрет сброса штрафных карт (червы и дама пик) на первой взятке")
    void testCannotDropPenaltyOnFirstTrick() {
        completePassingPhase(game);
        int starter = game.getCurrentPlayerIndex();
        game.playCard(starter, new Card(Suit.CLUBS, Rank.TWO));

        for (int i = 0; i < 3; i++) {
            int idx = game.getCurrentPlayerIndex();
            Player p = game.getPlayers().get(idx);
            List<Card> valid = game.getValidMoves(idx);

            boolean hasSafe = p.getPlayerCardList().stream()
                    .anyMatch(c -> c.suit() != Suit.HEARTS && !(c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN));
            if (hasSafe) {
                assertTrue(valid.stream().noneMatch(c ->
                        c.suit() == Suit.HEARTS || (c.suit() == Suit.SPADES && c.rank() == Rank.QUEEN)));
            }
            game.playCard(idx, valid.getFirst());
        }
    }

    @Test
    @DisplayName("15. Запрет захода с червей до их пробоя")
    void testCannotLeadHeartsBeforeBroken() {
        completePassingPhase(game);
        // Сыграем первую взятку безопасно
        for (int i = 0; i < 4; i++) {
            int idx = game.getCurrentPlayerIndex();
            game.playCard(idx, game.getValidMoves(idx).getFirst());
        }

        int leader = game.getCurrentPlayerIndex();
        Player leaderPlayer = game.getPlayers().get(leader);
        boolean hasNonHearts = leaderPlayer.getPlayerCardList().stream().anyMatch(c -> c.suit() != Suit.HEARTS);
        Card heartCard = leaderPlayer.getPlayerCardList().stream()
                .filter(c -> c.suit() == Suit.HEARTS)
                .findFirst()
                .orElse(null);

        if (hasNonHearts && heartCard != null) {
            assertThrows(IllegalArgumentException.class, () -> game.playCard(leader, heartCard));
        }
    }

    // --- 4. Тесты подсчёта очков и раундов ---

    @Test
    @DisplayName("16. Подсчёт штрафных очков игрока (1 за черву, 13 за даму пик)")
    void testPlayerPenaltyCalculation() {
        Player p = new Player(0, "Test");
        p.collectTrick(List.of(
                new Card(Suit.HEARTS, Rank.ACE),
                new Card(Suit.HEARTS, Rank.TWO),
                new Card(Suit.SPADES, Rank.QUEEN),
                new Card(Suit.DIAMONDS, Rank.KING)
        ));
        assertEquals(15, p.calculateRoundPenalty());
    }

    @Test
    @DisplayName("17. Каждый 4-й раунд пропускает фазу обмена и начинается сразу с PLAYING")
    void testEveryFourthRoundSkipsPassing() {
        Random rnd = new Random(FIXED_SEED);
        while (game.getRoundNumber() < 4 && game.getPhase() != GamePhase.GAME_OVER) {
            stepGame(game, rnd);
        }
        if (game.getRoundNumber() == 4 && game.getPhase() != GamePhase.GAME_OVER) {
            assertEquals(GamePhase.PLAYING, game.getPhase());
        }
    }

    @Test
    @DisplayName("18. После окончания раунда карты и взятки очищаются, раздаётся по 13 новых карт")
    void testNewRoundResetsHandsAndTricks() {
        Random rnd = new Random(FIXED_SEED);
        while (game.getRoundNumber() == 1) {
            stepGame(game, rnd);
        }
        assertEquals(2, game.getRoundNumber());
        for (Player p : game.getPlayers()) {
            assertEquals(13, p.getPlayerCardList().size());
            assertEquals(0, p.calculateRoundPenalty());
        }
    }
    // --- 5. Тесты воспроизводимости и полной партии ---
    @Test
    @DisplayName("19. Воспроизводимость: одинаковый seed даёт абсолютно идентичную партию")
    void testDeterminismWithSameSeed() {
        HeartsGame game1 = new HeartsGame(DEFAULT_NAMES, 12345L);
        HeartsGame game2 = new HeartsGame(DEFAULT_NAMES, 12345L);
        runFullGame(game1, new Random(12345L));
        runFullGame(game2, new Random(12345L));
        assertEquals(GamePhase.GAME_OVER, game1.getPhase());
        assertEquals(game1.getRoundNumber(), game2.getRoundNumber());
        assertEquals(game1.getEventLog().size(), game2.getEventLog().size());
        for (int i = 0; i < 4; i++) {
            assertEquals(game1.getPlayers().get(i).getTotalScore(),
                    game2.getPlayers().get(i).getTotalScore());
        }
    }
    @Test
    @DisplayName("20. Полная партия до 100 очков завершается корректно и определяет победителя")
    void testFullGameReaches100PointsAndEnds() {
        runFullGame(game, new Random(FIXED_SEED));
        assertEquals(GamePhase.GAME_OVER, game.getPhase());
        assertTrue(game.getPlayers().stream().anyMatch(p -> p.getTotalScore() >= 100));
        int totalAllPlayers = game.getPlayers().stream().mapToInt(Player::getTotalScore).sum();
        assertEquals(0, totalAllPlayers % 26);
        assertEquals(EventType.GAME_OVER, game.getEventLog().getLast().type());
    }
    @Test
    @DisplayName("21. getValidMoves возвращает пустой список для игрока, чей ход сейчас не идёт")
    void testGetValidMovesForInactivePlayerIsEmpty() {
        completePassingPhase(game);
        int active = game.getCurrentPlayerIndex();
        int inactive = (active + 1) % 4;
        assertTrue(game.getValidMoves(inactive).isEmpty());
    }
    @Test
    @DisplayName("22. Возвращаемые коллекции из геттеров защищены от модификации извне")
    void testGettersReturnUnmodifiableLists() {
        assertThrows(UnsupportedOperationException.class, () -> game.getPlayers().clear());
        assertThrows(UnsupportedOperationException.class, () -> game.getCurrentTrickCards().clear());
        assertThrows(UnsupportedOperationException.class, () -> game.getEventLog().clear());
    }
    // --- Вспомогательные методы для прогона симуляции ---
    private void completePassingPhase(HeartsGame g) {
        if (g.getPhase() != GamePhase.PASSING) return;
        for (int i = 0; i < 4; i++) {
            List hand = g.getPlayers().get(i).getPlayerCardList();
            g.passCards(i, new ArrayList<>(hand.subList(0, 3)));
        }
    }
    private void stepGame(HeartsGame g, Random rnd) {
        if (g.getPhase() == GamePhase.PASSING) {
            completePassingPhase(g);
        } else if (g.getPhase() == GamePhase.PLAYING) {
            int current = g.getCurrentPlayerIndex();
            List valid = g.getValidMoves(current);
            Card chosen = (Card) valid.get(rnd.nextInt(valid.size()));
            g.playCard(current, chosen);
        }
    }
    private void runFullGame(HeartsGame g, Random rnd) {
        int safetyCounter = 0;
        while (g.getPhase() != GamePhase.GAME_OVER && safetyCounter < 10_000) {
            stepGame(g, rnd);
            safetyCounter++;
        }
    }
}
