package core;

import java.util.ArrayList;
import java.util.List;

public class ValidationJournal {

    public static class Trial {
        public final int trialId;
        public final String model;
        public final double score;

        public Trial(int trialId, String model, double score) {
            this.trialId = trialId;
            this.model = model;
            this.score = score;
        }

        @Override
        public String toString() {
            return trialId + ":" + model + "(" + score + ")";
        }
    }

    // --- Lista simplemente enlazada (SLList) ---
    public static class SLList {
        private static class Node {
            Trial val;
            Node next;
            Node(Trial val) { this.val = val; }
        }

        private Node head, tail;
        private int size;

        public void addLast(Trial t) {
            Node n = new Node(t);
            if (size == 0) {
                head = tail = n;
            } else {
                tail.next = n;
                tail = n;
            }
            size++;
        }

        public boolean removeTrial(int trialId) {
            Node prev = null, curr = head;
            while (curr != null) {
                if (curr.val.trialId == trialId) {
                    if (prev == null) head = curr.next;
                    else prev.next = curr.next;
                    if (curr == tail) tail = prev;
                    size--;
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            return false;
        }

        public List<Integer> ids() {
            List<Integer> out = new ArrayList<>();
            for (Node c = head; c != null; c = c.next) out.add(c.val.trialId);
            return out;
        }

        public int size() { return size; }
    }

    // --- Lista doblemente enlazada con centinela (DLList) ---
    public static class DLList {
        private static class Node {
            Trial val;
            Node prev, next;
            Node(Trial val) { this.val = val; }
        }

        private final Node dummy;
        private int size;

        public DLList() {
            dummy = new Node(null);
            dummy.prev = dummy;
            dummy.next = dummy;
            size = 0;
        }

        public void addLast(Trial t) {
            Node n = new Node(t);
            Node last = dummy.prev;
            n.prev = last;
            n.next = dummy;
            last.next = n;
            dummy.prev = n;
            size++;
        }

        public boolean removeTrial(int trialId) {
            for (Node c = dummy.next; c != dummy; c = c.next) {
                if (c.val.trialId == trialId) {
                    c.prev.next = c.next;
                    c.next.prev = c.prev;
                    size--;
                    return true;
                }
            }
            return false;
        }

        public List<Integer> ids() {
            List<Integer> out = new ArrayList<>();
            for (Node c = dummy.next; c != dummy; c = c.next) out.add(c.val.trialId);
            return out;
        }

        public int size() { return size; }
    }

    public static void main(String[] args) {
        SLList sl = new SLList();
        DLList dl = new DLList();
        Trial[] trials = {
            new Trial(1, "M1", 0.70),
            new Trial(2, "M1", 0.70), // empatado
            new Trial(3, "M2", 0.80)
        };
        for (Trial t : trials) {
            sl.addLast(t);
            dl.addLast(t);
        }
        sl.removeTrial(2);
        dl.removeTrial(2);

        System.out.println("S02 OK | SL=" + sl.ids() + " | DL=" + dl.ids() + " | iguales=" + sl.ids().equals(dl.ids()));
    }
}