package com.studyontv.tv;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;

/** Round-local coverage, in the store's existing random/spaced-priority order. */
final class RoundQuestionPicker {
    static final class Pick {
        final String id;
        final Set<String> presentedIds;
        Pick(String id, Set<String> presentedIds) {
            this.id = id;
            this.presentedIds = Collections.unmodifiableSet(new LinkedHashSet<>(presentedIds));
        }
    }

    private RoundQuestionPicker() {}

    static Pick pick(Collection<String> orderedIds, Set<String> presentedIds, String lastId) {
        LinkedHashSet<String> available = new LinkedHashSet<>();
        for (String id : orderedIds) if (id != null && !id.isEmpty()) available.add(id);
        if (available.isEmpty()) return null;
        // Deleted/disabled IDs cannot accumulate indefinitely in practice mode.
        LinkedHashSet<String> seen = new LinkedHashSet<>(presentedIds);
        seen.retainAll(available);
        if (available.contains(lastId)) seen.add(lastId); // Old active rounds had no history.
        String next = firstUnseen(available, seen);
        if (next == null) {
            // Insufficient bank: cover it before recycling, never lower the unlock target.
            seen.clear();
            if (available.contains(lastId)) seen.add(lastId);
            next = firstUnseen(available, seen);
            if (next == null) next = available.iterator().next(); // Sole valid question.
        }
        seen.add(next);
        return new Pick(next, seen);
    }

    private static String firstUnseen(Set<String> available, Set<String> seen) {
        for (String id : available) if (!seen.contains(id)) return id;
        return null;
    }
}
