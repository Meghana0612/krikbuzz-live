package com.krikbuzz.match;

import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Enable on exactly one instance (SIMULATOR_ENABLED). */
@Component
@ConditionalOnProperty(name = "app.simulator.enabled", havingValue = "true")
public class Simulator {
    private final MatchService matches;

    public Simulator(MatchService matches) { this.matches = matches; }

    @Scheduled(fixedRateString = "${app.simulator.interval-ms}", initialDelay = 2000)
    public void tick() {
        try {
            matches.bowl("demo");
        } catch (RuntimeException e) {
            LoggerFactory.getLogger(Simulator.class).warn("Ball failed, will retry on the next tick", e);
        }
    }
}
