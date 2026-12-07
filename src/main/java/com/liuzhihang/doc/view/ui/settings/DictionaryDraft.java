package com.liuzhihang.doc.view.ui.settings;

import com.liuzhihang.doc.view.config.EasyDocConfig;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/** Keeps edits relative to what the user saw when opening or resetting the settings. */
final class DictionaryDraft {
    private record Term(String project, String word) {}

    private final TreeMap<String, String> global;
    private final TreeMap<String, TreeMap<String, String>> projects = new TreeMap<>();
    private final Map<Term, String> changes = new HashMap<>();

    DictionaryDraft(EasyDocConfig settings, Collection<String> openProjects) {
        synchronized (settings) {
            global = new TreeMap<>(settings.getWordMap());
            settings.getProjectWordMap().forEach((key, values) -> projects.put(key, new TreeMap<>(values)));
        }
        openProjects.forEach(key -> projects.computeIfAbsent(key, ignored -> new TreeMap<>()));
    }

    Collection<String> projectKeys() {
        return projects.keySet();
    }

    private Map<String, String> original(String project) {
        return project == null ? global : projects.get(project);
    }

    Map<String, String> entries(String project) {
        var result = new TreeMap<>(original(project));
        changes.forEach((term, meaning) -> {
            if (Objects.equals(project, term.project)) {
                if (meaning == null) {
                    result.remove(term.word);
                } else {
                    result.put(term.word, meaning);
                }
            }
        });
        return result;
    }

    void edit(String project, String word, String meaning) {
        Term term = new Term(project, word);
        var original = original(project);
        boolean reverted = meaning == null ? !original.containsKey(word) : meaning.equals(original.get(word));
        if (reverted) {
            changes.remove(term);
        } else {
            changes.put(term, meaning);
        }
    }

    boolean isModified() {
        return !changes.isEmpty();
    }

    /** Export current dictionaries together with unapplied edits, without changing persisted settings. */
    EasyDocConfig preview(EasyDocConfig live) {
        var snapshot = new EasyDocConfig();
        synchronized (live) {
            snapshot.setWordMap(new TreeMap<>(live.getWordMap()));
            live.getProjectWordMap().forEach((key, values) -> snapshot.getProjectWordMap().put(key, new TreeMap<>(values)));
        }
        applyTo(snapshot);
        return snapshot;
    }

    void applyTo(EasyDocConfig target) {
        synchronized (target) {
            changes.forEach((term, meaning) -> target.updateMapping(term.project, term.word, meaning));
        }
    }
}
