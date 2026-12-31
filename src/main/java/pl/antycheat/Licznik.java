package pl.antycheat;

import java.util.ArrayDeque;

final class Licznik {
    private final ArrayDeque<Long> czasy = new ArrayDeque<>();

    int dodaj(long okno) {
        long teraz = System.currentTimeMillis();
        czasy.addLast(teraz);
        while (teraz - czasy.peekFirst() > okno) czasy.pollFirst();
        return czasy.size();
    }
}
