package at.hsol.fountainizer.plugin.action;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The ids of the editor's actions are the names of their shortcuts in the settings (spec 7.1). */
class BuiltInActionTest {

    @Test
    void theIdIsTheNameInCamelCase() {
        assertEquals("save", BuiltInAction.SAVE.id());
        assertEquals("saveAs", BuiltInAction.SAVE_AS.id());
        assertEquals("findReplace", BuiltInAction.FIND_REPLACE.id());
        assertEquals("showInDetails", BuiltInAction.SHOW_IN_DETAILS.id());
    }
}
