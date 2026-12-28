package com.krikbuzz.domain;

import java.util.ArrayList;
import java.util.List;

/** Fictional squads for the demo match. Team A bats first. */
public final class Teams {
    public static final String A = "Mumbai Monsoons";
    public static final String B = "Hyderabad Falcons";

    public static final List<String> SQUAD_A = List.of("Aarav Mehta", "Kabir Shah", "Vihaan Rao", "Ishaan Patil",
            "Reyansh Nair", "Arjun Desai", "Dhruv Kulkarni", "Neel Joshi", "Yash Gupte", "Om Sawant", "Parth Bhosale");
    public static final List<String> SQUAD_B = List.of("Sai Reddy", "Rohan Varma", "Aditya Naidu", "Karthik Rao",
            "Faizan Ali", "Nikhil Goud", "Varun Chary", "Imran Baig", "Teja Sharma", "Harsha Vardhan", "Manoj Yadav");

    private Teams() {}

    public static String batting(int innings) { return innings == 1 ? A : B; }

    public static List<String> battingSquad(int innings) { return innings == 1 ? SQUAD_A : SQUAD_B; }

    public static List<String> bowlingSquad(int innings) { return innings == 1 ? SQUAD_B : SQUAD_A; }

    public static List<String> allPlayers() {
        List<String> all = new ArrayList<>(SQUAD_A);
        all.addAll(SQUAD_B);
        return all;
    }
}
