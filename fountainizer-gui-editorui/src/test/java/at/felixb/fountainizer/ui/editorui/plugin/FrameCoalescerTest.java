package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** A value is shown at most once for each frame, the newest one. */
class FrameCoalescerTest {

    @Test
    void onlyTheNewestValueOfAFrameIsShown() {
        List<Runnable> frames = new ArrayList<>();
        List<String> shown = new ArrayList<>();
        FrameCoalescer<String> coalescer = new FrameCoalescer<>(frames::add, shown::add);
        coalescer.submit("a");
        coalescer.submit("b");
        coalescer.submit("c");
        assertEquals(1, frames.size(), "one frame is asked for");
        frames.removeFirst().run();
        assertEquals(List.of("c"), shown);

        coalescer.submit("d");
        assertEquals(1, frames.size(), "the next value asks for the next frame");
        frames.removeFirst().run();
        assertEquals(List.of("c", "d"), shown);
    }
}
