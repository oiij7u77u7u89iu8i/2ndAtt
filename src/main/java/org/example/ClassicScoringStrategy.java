package org.example;

import java.util.List;

/**
 * Классическая стратегия подсчёта очков: 1 очко за каждую черву, 13 за даму пик,
 * а при сборе всех 26 очков одним игроком — перенос 26 очков всем соперникам.
 */
public class ClassicScoringStrategy implements ScoringStrategy {

    @Override
    public void applyRoundScores(List<Player> players) {
        int count = players.size();
        int[] penalties = new int[count];
        int moonShooter = -1;

        for (int i = 0; i < count; i++) {
            penalties[i] = players.get(i).calculateRoundPenalty();
            if (penalties[i] == 26) {
                moonShooter = i;
            }
        }

        if (moonShooter != -1) {
            for (int i = 0; i < count; i++) {
                if (i != moonShooter) {
                    players.get(i).addScore(26);
                }
            }
        } else {
            for (int i = 0; i < count; i++) {
                players.get(i).addScore(penalties[i]);
            }
        }
    }
}