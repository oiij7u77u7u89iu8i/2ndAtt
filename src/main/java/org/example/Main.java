package org.example;

import java.util.*;

public class Main {


    /**
     * Точка входа и консольный интерфейс для карточной игры «Червы» (Hearts).
     * Управляет выбором режима (человек против ботов или симуляция ботов),
     * обработкой пользовательского ввода и выводом игровых событий и итогов в терминал.
     */


    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        long seed = System.currentTimeMillis();

        System.out.print("1 — Человек против 3 ботов, 2 — Автосимуляция 4 ботов: ");
        String modeInput = scanner.nextLine().trim();
        boolean humanPlays = !"2".equals(modeInput);

        List<String> names = humanPlays ? List.of("Вы", "Бот-Запад", "Бот-Север", "Бот-Восток") : List.of("Бот-1", "Бот-2", "Бот-3", "Бот-4");

        HeartsGame game = new HeartsGame(names, seed);
        Random botRandom = new Random(seed);

        System.out.println("Партия запущена с seed = " + seed);
        printEvents(game.getEventLog());

        while (game.getPhase() != GamePhase.GAME_OVER) {
            if (game.getPhase() == GamePhase.PASSING) {
                handlePassingPhase(game, scanner, botRandom, humanPlays);
            } else if (game.getPhase() == GamePhase.PLAYING) {
                handlePlayingPhase(game, scanner, botRandom, humanPlays);
            }
        }

        printFinalScores(game);
    }

    private static void handlePassingPhase(HeartsGame game, Scanner scanner, Random botRandom, boolean humanPlays) {
        for (int i = 0; i < 4; i++) {
            Player player = game.getPlayers().get(i);
            List<Card> chosenCards;

            if (humanPlays && i == 0) {
                chosenCards = askHumanForThreeCards(scanner, player);
            } else {
                List<Card> hand = new ArrayList<>(player.getPlayerCardList());
                Collections.shuffle(hand, botRandom);
                chosenCards = hand.subList(0, 3);
            }

            List<GameEvent> events = game.passCards(i, chosenCards);
            printEvents(events);
        }
    }

    private static void handlePlayingPhase(HeartsGame game, Scanner scanner, Random botRandom, boolean humanPlays) {
        int currentIdx = game.getCurrentPlayerIndex();
        Player currentPlayer = game.getPlayers().get(currentIdx);
        List<Card> validMoves = game.getValidMoves(currentIdx);

        Card chosenCard;
        if (humanPlays && currentIdx == 0) {
            chosenCard = askHumanForMove(scanner, game, currentPlayer, validMoves);
        } else {
            chosenCard = validMoves.get(botRandom.nextInt(validMoves.size()));
        }

        try {
            List<GameEvent> events = game.playCard(currentIdx, chosenCard);
            printEvents(events);
        } catch (RuntimeException e) {
            System.out.println("Ошибка хода: " + e.getMessage());
        }
    }

    private static List<Card> askHumanForThreeCards(Scanner scanner, Player human) {
        List<Card> hand = sortCards(human.getPlayerCardList());
        System.out.println("\n--- Фаза обмена карт ---");
        printCardList(hand);

        while (true) {
            System.out.print("Введите номера 3 карт для передачи через пробел (например, 1 5 12): ");
            String[] parts = scanner.nextLine().trim().split("\\s+");
            if (parts.length != 3) {
                System.out.println("Нужно выбрать ровно 3 карты.");
                continue;
            }
            try {
                Set<Integer> indices = new LinkedHashSet<>();
                for (String part : parts) {
                    int idx = Integer.parseInt(part) - 1;
                    if (idx < 0 || idx >= hand.size()) {
                        throw new IndexOutOfBoundsException();
                    }
                    indices.add(idx);
                }
                if (indices.size() != 3) {
                    System.out.println("Карты не должны повторяться.");
                    continue;
                }
                List<Card> result = new ArrayList<>();
                for (int idx : indices) {
                    result.add(hand.get(idx));
                }
                return result;
            } catch (Exception e) {
                System.out.println("Некорректный ввод. Попробуйте снова.");
            }
        }
    }

    private static Card askHumanForMove(Scanner scanner, HeartsGame game, Player human, List<Card> validMoves) {
        List<Card> hand = sortCards(human.getPlayerCardList());
        System.out.println("\nНа столе сейчас: " + game.getCurrentTrickCards());
        System.out.println("Ваши карты:");
        for (int i = 0; i < hand.size(); i++) {
            Card c = hand.get(i);
            String mark = validMoves.contains(c) ? " [можно ходить]" : "";
            System.out.printf("  %2d. %s%s%n", i + 1, c, mark);
        }

        while (true) {
            System.out.print("Выберите номер карты для хода: ");
            try {
                int idx = Integer.parseInt(scanner.nextLine().trim()) - 1;
                if (idx >= 0 && idx < hand.size()) {
                    Card selected = hand.get(idx);
                    if (validMoves.contains(selected)) {
                        return selected;
                    }
                    System.out.println("Этой картой сейчас ходить нельзя по правилам.");
                } else {
                    System.out.println("Нет карты с таким номером.");
                }
            } catch (NumberFormatException e) {
                System.out.println("Введите число.");
            }
        }
    }

    private static List<Card> sortCards(List<Card> cards) {
        List<Card> sorted = new ArrayList<>(cards);
        sorted.sort(Comparator.comparing(Card::suit).thenComparing(c -> c.rank().getValue()));
        return sorted;
    }

    private static void printCardList(List<Card> cards) {
        for (int i = 0; i < cards.size(); i++) {
            System.out.printf("  %2d. %s%n", i + 1, cards.get(i));
        }
    }

    private static void printEvents(List<GameEvent> events) {
        for (GameEvent event : events) {
            System.out.println("[" + event.type() + "] " + event.details());
        }
    }

    private static void printFinalScores(HeartsGame game) {
        System.out.println("\n=== Итоговая таблица очков ===");
        game.getPlayers().stream().sorted(Comparator.comparingInt(Player::getTotalScore)).forEach(p -> System.out.printf("%s: %d очков%n", p.getName(), p.getTotalScore()));
    }
}
