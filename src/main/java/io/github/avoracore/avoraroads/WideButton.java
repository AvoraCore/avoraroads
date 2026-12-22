// Copyright (c) 2026 AvoraCore. All Rights Reserved.
package io.github.avoracore.avoraroads;

import java.util.function.IntConsumer;

/** Menu buttons travel as one byte in this version; numbers from 64 on are sent as two clicks, the page first. */
public final class WideButton {
    private static final int PAGE = 64;
    private int page;

    public static void click(int id, IntConsumer send) {
        if (id >= PAGE) {
            send.accept(PAGE + id / PAGE);
        }
        send.accept(id % PAGE);
    }

    /** The number meant by a received click, or -1 if it only picked the page. */
    public int receive(int id) {
        if (id < 0) {
            return -1;
        }
        if (id >= PAGE) {
            page = id - PAGE;
            return -1;
        }
        int full = page * PAGE + id;
        page = 0;
        return full;
    }
}
