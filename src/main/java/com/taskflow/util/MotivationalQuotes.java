package com.taskflow.util;

import java.time.LocalDate;
import java.util.List;

public final class MotivationalQuotes {

    private static final List<String> QUOTES = List.of(
        "Small daily progress compounds into extraordinary results.",
        "Focus on being productive instead of busy.",
        "The secret of getting ahead is getting started.",
        "Clarity precedes mastery. Plan your day with intention.",
        "Done is better than perfect—keep moving forward.",
        "One focused hour beats four distracted ones.",
        "Discipline is choosing what you want most over what you want now.",
        "Every completed task builds momentum for the next one."
    );

    private MotivationalQuotes() {
    }

    public static String quoteForToday() {
        int index = Math.abs(LocalDate.now().getDayOfYear()) % QUOTES.size();
        return QUOTES.get(index);
    }
}
