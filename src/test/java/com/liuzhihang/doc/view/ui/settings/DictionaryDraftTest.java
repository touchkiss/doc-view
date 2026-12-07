package com.liuzhihang.doc.view.ui.settings;

import com.liuzhihang.doc.view.config.EasyDocConfig;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.*;

public class DictionaryDraftTest {
    @Test
    public void applyMergesOnlyEditedKeysAcrossScopes() {
        var live = new EasyDocConfig();
        live.updateMapping(null, "removed", "old");
        live.updateMapping(null, "externalEdit", "old");
        live.updateMapping("project", "externalDelete", "old");
        var draft = new DictionaryDraft(live, List.of("untouched"));
        live.updateMapping(null, "externalEdit", "updated");
        live.updateMapping("project", "externalDelete", null);
        live.updateMapping("project", "reviewed", "review");
        live.updateMapping("newProject", "unrelated", "external");
        assertFalse(draft.isModified());

        draft.edit(null, "removed", null);
        draft.edit(null, "local", "");
        draft.edit("project", "local", "project definition");
        assertTrue(draft.isModified());
        assertFalse(live.getWordMap().containsKey("local"));
        var exported = draft.preview(live);
        assertEquals("", exported.getWordMap().get("local"));
        assertEquals("review", exported.getProjectWordMap().get("project").get("reviewed"));
        assertFalse(live.getWordMap().containsKey("local"));
        draft.applyTo(live);

        assertEquals(Map.of("externalEdit", "updated", "local", ""), live.getWordMap());
        assertEquals(Map.of("local", "project definition", "reviewed", "review"), live.getProjectWordMap().get("project"));
        assertEquals(Map.of("unrelated", "external"), live.getProjectWordMap().get("newProject"));
        assertFalse(live.getProjectWordMap().containsKey("untouched"));
    }

    @Test
    public void undoPreservesIndependentChangeToSameTerm() {
        var settings = new EasyDocConfig();
        settings.updateMapping(null, "term", "initial");
        var draft = new DictionaryDraft(settings, List.of("open"));
        draft.edit(null, "term", "draft");
        draft.edit("open", "new", "value");
        settings.updateMapping(null, "term", "review");
        draft.edit(null, "term", "initial");
        draft.edit("open", "new", null);
        assertFalse(draft.isModified());
        draft.applyTo(settings);
        assertEquals("review", settings.getWordMap().get("term"));
        assertTrue(settings.getProjectWordMap().isEmpty());
    }
}
