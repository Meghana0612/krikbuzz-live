package com.krikbuzz.live;

/** Sends a message to every fan of a match, on every instance. seq 0 = unsequenced. */
public interface Publisher {
    void publish(String matchId, long seq, String json);
}
