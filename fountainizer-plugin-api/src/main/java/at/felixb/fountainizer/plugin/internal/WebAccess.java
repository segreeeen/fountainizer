package at.felixb.fountainizer.plugin.internal;

import at.felixb.fountainizer.plugin.component.Web;

import java.util.Objects;
import java.util.function.Function;

/**
 * The editor's way to the messages a {@link Web} posts, which plugins do not see: {@link Web} hands over the access
 * when its class is loaded.
 */
public final class WebAccess {

    private static volatile Function<Web, WebPosts> posts;

    private WebAccess() {
    }

    /** Called once by {@link Web}, with the way to the messages of each page. */
    public static void use(Function<Web, WebPosts> access) {
        posts = Objects.requireNonNull(access);
    }

    /** Where the pages of {@code web} get what the plugin posts. */
    public static WebPosts posts(Web web) {
        return posts.apply(Objects.requireNonNull(web)); // web exists, so its class has handed over the access
    }
}
