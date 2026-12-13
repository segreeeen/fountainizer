package at.felixb.fountainizer.ui.editorui.update;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * A newer version offered to the user: a release, or a snapshot if the user wants them too.
 *
 * @param version   the version
 * @param published when a snapshot was published; null for a release
 * @param download  the address that downloads it, in the kind of the running editor
 */
public record Offer(Version version, Instant published, URI download) {

    /**
     * How long after the build of a snapshot it may be published and still count as the same: its time in the
     * repository is the moment of the upload, which follows the build.
     */
    static final Duration UPLOAD_TIME = Duration.ofHours(1);

    /**
     * The newer version to offer to {@code running}, given what the repository has; none if it is up to date.
     * A newer release comes first; a snapshot only if {@code snapshotsToo}: one with a higher number, or the
     * same snapshot as the running one but published well after it was built. An editor from a Linux package gets
     * releases only, as its package sources have no snapshots.
     */
    public static Optional<Offer> of(Installation running, Repository.Found found, boolean snapshotsToo) {
        Version current = running.version();
        Optional<Offer> release = found.release().filter(version -> version.isNewerThan(current))
                .map(version -> new Offer(version, null, running.download(false)));
        if (release.isPresent() || !snapshotsToo || running.fromPackage()) {
            return release;
        }
        return found.snapshot().filter(snapshot -> snapshot.version().isNewerThan(current)
                        || snapshot.version().equals(current) && running.built() != null
                        && snapshot.published().isAfter(running.built().plus(UPLOAD_TIME)))
                .map(snapshot -> new Offer(snapshot.version(), snapshot.published(), running.download(true)));
    }

    /** Whether it is a snapshot. */
    public boolean snapshot() {
        return published != null;
    }

    /**
     * What names it when the user skips it: the version, and for a snapshot also when it was published, as every
     * snapshot of a version has the same number.
     */
    public String name() {
        return snapshot() ? version.text() + "@" + published : version.text();
    }
}
