package com.krikbuzz.domain;

import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.function.Consumer;
import java.util.function.LongFunction;
import java.util.function.LongSupplier;

/**
 * One connected fan. A single virtual thread does all sending, so replay always finishes before
 * live messages, order is preserved, and a slow phone delays nobody else.
 */
public final class Subscriber {
    public record Message(long seq, String json) {}

    /** Returns up to PAGE stored balls with seq greater than the argument, in order. */
    public interface Loader extends LongFunction<List<Message>> {}

    public static final int PAGE = 500;

    private final BlockingQueue<Message> queue = new LinkedBlockingQueue<>(1000);
    private final Consumer<String> send;
    private final Loader loader;
    private final Runnable onFailure;
    private final Thread worker;
    private long last;

    public Subscriber(Consumer<String> send, Loader loader, Long since, LongSupplier currentSeq, Runnable onFailure) {
        this.send = send;
        this.loader = loader;
        this.onFailure = onFailure;
        this.worker = Thread.ofVirtual().unstarted(() -> run(since, currentSeq));
    }

    public void start() { worker.start(); }

    public void stop() { worker.interrupt(); }

    /** seq 0 means an unsequenced message (commentary, chat, leaderboard). Never blocks. */
    public void offer(long seq, String json) {
        if (!queue.offer(new Message(seq, json))) {
            stop();
            onFailure.run(); // too far behind: close, the client reconnects with its last seq
        }
    }

    private void run(Long since, LongSupplier currentSeq) {
        try {
            long head = currentSeq.getAsLong();
            last = since == null ? head : Math.max(0, Math.min(since, head));
            if (since != null) catchUp(Long.MAX_VALUE);
            while (!Thread.currentThread().isInterrupted()) {
                Message m = queue.take();
                if (m.seq() == 0) {
                    send.accept(m.json());
                } else if (m.seq() > last) {
                    if (m.seq() > last + 1) catchUp(m.seq() - 1); // fill a gap before this ball
                    send.accept(m.json());
                    last = m.seq();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (RuntimeException e) {
            onFailure.run();
        }
    }

    private void catchUp(long upTo) {
        while (true) {
            List<Message> page = loader.apply(last);
            for (Message m : page) {
                if (m.seq() > upTo) return;
                send.accept(m.json());
                last = m.seq();
            }
            if (page.size() < PAGE) return;
        }
    }
}
