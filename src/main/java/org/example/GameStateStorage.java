package org.example;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Обеспечивает сохранение состояния партии в JSON, восстановление игры без потерь
 * и повтор (replay) партии из записанного журнала действий.
 */
public class GameStateStorage {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /**
     * Запись одного действия игрока (обмен 3 карт или ход 1 картой).
     */
    public static class ActionRecord {
        public String actionType; // "PASS" или "PLAY"
        public int playerIndex;
        public List<Card> cards;

        public ActionRecord(String actionType, int playerIndex, List<Card> cards) {
            this.actionType = actionType;
            this.playerIndex = playerIndex;
            this.cards = new ArrayList<>(cards);
        }
    }

    /**
     * Полный снимок партии для сериализации в JSON.
     */
    public static class SavedGameSnapshot {
        public long seed;
        public List<String> playerNames;
        public GamePhase currentPhase;
        public List<Integer> playerScores;
        public List<List<Card>> playerHands;
        public List<ActionRecord> actionHistory;
    }

    /**
     * Сохраняет текущее состояние игры и историю ходов в JSON-файл.
     *
     * @param game          экземпляр текущей игры
     * @param seed          зерно генератора случайных чисел партии
     * @param actionHistory список всех выполненных действий с начала партии
     * @param filePath      путь к выходному JSON-файлу
     * @throws IOException при ошибке записи файла
     */
    public static void saveGame(
            HeartsGame game,
            long seed,
            List<ActionRecord> actionHistory,
            Path filePath) throws IOException {

        SavedGameSnapshot snapshot = new SavedGameSnapshot();
        snapshot.seed = seed;
        snapshot.currentPhase = game.getPhase();
        snapshot.playerNames = game.getPlayers().stream().map(Player::getName).toList();
        snapshot.playerScores = game.getPlayers().stream().map(Player::getTotalScore).toList();
        snapshot.playerHands = game.getPlayers().stream()
                .map(p -> (List<Card>) new ArrayList<>(p.getPlayerCardList()))
                .toList();
        snapshot.actionHistory = new ArrayList<>(actionHistory);

        Files.writeString(filePath, GSON.toJson(snapshot));
    }

    /**
     * Результат восстановления партии из JSON.
     */
    public record RestoredSession(
            HeartsGame game,
            long seed,
            List<ActionRecord> actionHistory
    ) {
    }

    /**
     * Загружает JSON-файл и восстанавливает партию в точную сохранённую позицию
     * путём детерминированного воспроизведения журнала действий.
     *
     * @param filePath путь к JSON-файлу сохранения
     * @return восстановленная сессия игры
     * @throws IOException при ошибке чтения файла
     */
    /**
     * Загружает JSON-файл и восстанавливает партию в точную сохранённую позицию без вывода в консоль.
     *
     * @param filePath путь к JSON-файлу сохранения
     * @return восстановленная сессия игры
     * @throws IOException при ошибке чтения файла
     */
    public static RestoredSession loadAndReplayGame(Path filePath) throws IOException {
        return loadAndReplayGame(filePath, false);
    }

    /**
     * Загружает JSON-файл и восстанавливает партию путём детерминированного воспроизведения журнала действий.
     *
     * @param filePath    путь к JSON-файлу сохранения
     * @param printEvents выводить ли события воспроизводимых ходов в консоль
     * @return восстановленная сессия игры
     * @throws IOException при ошибке чтения файла
     */
    public static RestoredSession loadAndReplayGame(Path filePath, boolean printEvents) throws IOException {
        String json = Files.readString(filePath);
        SavedGameSnapshot snapshot = GSON.fromJson(json, SavedGameSnapshot.class);

        HeartsGame restoredGame = new HeartsGame(snapshot.playerNames, snapshot.seed);
        if (printEvents) {
            restoredGame.getEventLog().forEach(e -> System.out.println("[" + e.type() + "] " + e.details()));
        }

        for (ActionRecord action : snapshot.actionHistory) {
            List<GameEvent> events;
            if ("PASS".equals(action.actionType)) {
                events = restoredGame.passCards(action.playerIndex, action.cards);
            } else if ("PLAY".equals(action.actionType)) {
                events = restoredGame.playCard(action.playerIndex, action.cards.get(0));
            } else {
                continue;
            }
            if (printEvents) {
                events.forEach(e -> System.out.println("[" + e.type() + "] " + e.details()));
            }
        }

        if (restoredGame.getPhase() != snapshot.currentPhase) {
            throw new IllegalStateException("Ошибка восстановления: фаза игры не совпадает с сохранением.");
        }
        for (int i = 0; i < restoredGame.getPlayers().size(); i++) {
            int actualScore = restoredGame.getPlayers().get(i).getTotalScore();
            int expectedScore = snapshot.playerScores.get(i);
            if (actualScore != expectedScore) {
                throw new IllegalStateException("Ошибка восстановления: очки игрока " + i + " не совпадают.");
            }
        }

        return new RestoredSession(restoredGame, snapshot.seed, new ArrayList<>(snapshot.actionHistory));
    }
}