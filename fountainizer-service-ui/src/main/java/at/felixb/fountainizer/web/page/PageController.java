package at.felixb.fountainizer.web.page;

import at.felixb.fountainizer.web.document.DocumentStore;
import at.felixb.fountainizer.web.document.LiveDocument;
import at.felixb.fountainizer.web.fountain.FountainService;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;

@Controller
public class PageController {

    private final DocumentStore store;
    private final FountainService fountain;

    public PageController(DocumentStore store, FountainService fountain) {
        this.store = store;
        this.fountain = fountain;
    }

    @GetMapping("/")
    public String landing() {
        return "landing";
    }

    @PostMapping("/")
    public String create(@RequestParam(name = "name", required = false) String name,
                         @RequestParam(name = "owner", required = false) String owner) {
        return "redirect:/doc/" + store.create(name, owner).info().id();
    }

    @GetMapping("/doc/{id}")
    public String document(@PathVariable("id") String id, Model model) {
        Optional<LiveDocument> doc = parse(id).flatMap(store::find);
        if (doc.isEmpty()) return "not-found";
        model.addAttribute("doc", doc.get().info());
        return "document";
    }

    @GetMapping("/doc/{id}/pdf")
    public ResponseEntity<byte[]> pdf(@PathVariable("id") String id) throws IOException {
        Optional<LiveDocument> doc = parse(id).flatMap(store::find);
        if (doc.isEmpty()) return ResponseEntity.status(HttpStatus.NOT_FOUND).build();

        LiveDocument live = doc.get();
        String text;
        live.lock().lock();
        try {
            text = live.document().render();
        } finally {
            live.lock().unlock();
        }

        byte[] pdf = fountain.createPdf(text); // outside the lock, editing goes on meanwhile
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(live.info().name() + ".pdf", StandardCharsets.UTF_8).build().toString())
                .body(pdf);
    }

    private static Optional<UUID> parse(String id) {
        try {
            return Optional.of(UUID.fromString(id));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
