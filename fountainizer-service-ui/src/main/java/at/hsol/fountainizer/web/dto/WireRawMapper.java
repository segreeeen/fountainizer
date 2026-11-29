package at.hsol.fountainizer.web.dto;

import at.felixb.energa.presence.Raw;
import at.felixb.energa.presence.RawCaret;
import at.felixb.energa.presence.RawSelection;

import java.util.ArrayList;
import java.util.List;

public final class WireRawMapper {

    private WireRawMapper() {}

    public static List<Raw> toDomain(List<WireRaw> wire) {
        if (wire == null) return null;

        List<Raw> out = new ArrayList<>(wire.size());
        for (WireRaw w : wire) {
            if (w instanceof WireRawCaret c) {
                out.add(new RawCaret(c.position(), c.gravity()));
            } else if (w instanceof WireRawSelection s) {
                out.add(new RawSelection(
                        s.startPos(),
                        s.startGravity(),
                        s.endPos(),
                        s.endGravity(),
                        s.direction()
                ));
            } else {
                // sealed interface => should never happen unless reflection / older bytecode
                throw new IllegalArgumentException("Unknown WireRaw type: " + w);
            }
        }
        return out;
    }
}
