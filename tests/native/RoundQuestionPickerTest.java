package com.studyontv.tv;

import java.util.*;

public final class RoundQuestionPickerTest {
    private static int tests;
    private static Set<String> set(String... ids) { return new LinkedHashSet<>(Arrays.asList(ids)); }
    private static List<String> list(String... ids) { return Arrays.asList(ids); }
    private static void eq(Object expected, Object actual) {
        if (!Objects.equals(expected, actual)) throw new AssertionError(expected + " != " + actual);
    }
    private static void run(String label, Runnable test) {
        test.run(); tests++; System.out.println("ok " + tests + " - " + label);
    }
    private static RoundQuestionPicker.Pick pick(List<String> bank, Set<String> seen, String last) {
        return RoundQuestionPicker.pick(bank, seen, last);
    }

    public static void main(String[] args) {
        run("empty bank does not invent a question", () -> eq(null, pick(list(), set(), null)));
        run("first item respects store priority", () -> eq("due", pick(list("due", "new", "future"), set(), null).id));
        run("old two-row failure still finds third unseen", () ->
            eq("c", pick(list("a", "b", "c"), set("a", "b"), "b").id));
        run("cover all before repeat", () -> {
            Set<String> seen = set(); String last = null;
            for (String expected : list("a", "b", "c")) {
                RoundQuestionPicker.Pick p = pick(list("a", "b", "c"), seen, last);
                eq(expected, p.id); seen = p.presentedIds; last = p.id;
            }
            eq(set("a", "b", "c"), seen);
        });
        run("exhausted bank avoids immediate last", () -> {
            RoundQuestionPicker.Pick p = pick(list("a", "b", "c"), set("a", "b", "c"), "a");
            eq("b", p.id); eq(set("a", "b"), p.presentedIds);
        });
        run("two question bank remains completable without consecutive repeats", () -> {
            Set<String> seen = set(); String last = null;
            for (int i = 0; i < 15; i++) {
                RoundQuestionPicker.Pick p = pick(list("a", "b"), seen, last);
                eq(i % 2 == 0 ? "a" : "b", p.id);
                seen = p.presentedIds; last = p.id;
            }
        });
        run("sole question remains completable", () -> {
            RoundQuestionPicker.Pick p = pick(list("a"), set("a"), "a");
            eq("a", p.id); eq(set("a"), p.presentedIds);
        });
        run("legacy round excludes current question without history", () -> {
            RoundQuestionPicker.Pick p = pick(list("a", "b"), set(), "a");
            eq("b", p.id); eq(set("a", "b"), p.presentedIds);
        });
        run("restored persisted history continues coverage", () -> {
            RoundQuestionPicker.Pick before = pick(list("a", "b", "c"), set(), null);
            Set<String> saved = new LinkedHashSet<>(before.presentedIds);
            eq("b", pick(list("a", "b", "c"), saved, before.id).id);
        });
        run("new round has independent coverage", () -> {
            pick(list("a", "b"), set("a", "b"), "b");
            eq("a", pick(list("a", "b"), set(), null).id);
        });
        run("removed and disabled IDs are pruned", () -> {
            RoundQuestionPicker.Pick p = pick(list("a", "b"), set("gone", "a"), "gone");
            eq("b", p.id); eq(set("a", "b"), p.presentedIds);
        });
        run("bank additions become eligible before recycling", () ->
            eq("new", pick(list("a", "b", "new"), set("a", "b"), "b").id));
        run("no fixed bank size or SQL parameter ceiling", () -> {
            List<String> bank = new ArrayList<>(); Set<String> seen = new LinkedHashSet<>();
            for (int i = 0; i < 6000; i++) { bank.add("q" + i); if (i < 5999) seen.add("q" + i); }
            eq("q5999", pick(bank, seen, "q5998").id);
        });
        run("SQL-like IDs remain opaque", () -> {
            String id = "q' OR 1=1--";
            eq(id, pick(list(id, "other"), set(), null).id);
        });
        run("stale history bound is enabled bank not practice duration", () -> {
            Set<String> old = new LinkedHashSet<>(); for (int i = 0; i < 10000; i++) old.add("removed" + i);
            RoundQuestionPicker.Pick p = pick(list("a", "b"), old, null);
            eq(set("a"), p.presentedIds);
        });
        run("inputs and result cannot be accidentally mutated", () -> {
            Set<String> input = set("a"); List<String> bank = new ArrayList<>(list("a", "b"));
            RoundQuestionPicker.Pick p = pick(bank, input, "a");
            eq(set("a"), input); eq(list("a", "b"), bank);
            input.clear(); bank.clear(); eq(set("a", "b"), p.presentedIds);
            try { p.presentedIds.add("c"); throw new AssertionError("mutable"); }
            catch (UnsupportedOperationException expected) { }
        });
        run("duplicate malformed source entries do not exhaust coverage", () -> {
            RoundQuestionPicker.Pick p = pick(Arrays.asList(null, "", "a", "a", "b"), set("a"), "a");
            eq("b", p.id); eq(set("a", "b"), p.presentedIds);
        });
        run("repeated requests for same persisted state are side effect free", () -> {
            Set<String> seen = set("a");
            eq(pick(list("a", "b"), seen, "a").id, pick(list("a", "b"), seen, "a").id);
            eq(set("a"), seen);
        });
        System.out.println("Passed " + tests + " round picker production tests");
    }
}
