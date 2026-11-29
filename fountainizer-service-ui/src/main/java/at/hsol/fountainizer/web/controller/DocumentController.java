package at.hsol.fountainizer.web.controller;

import at.hsol.fountainizer.web.domain.DocumentInfo;
import at.hsol.fountainizer.web.service.EditorService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@Controller
public class DocumentController {

    private final EditorService editorService;

    @Autowired
    public DocumentController(EditorService editorService) {
        this.editorService = editorService;
    }

    @GetMapping("/")
    public String landing(Model model) {
        model.addAttribute("form", new CreateDocumentForm());
        return "landing";
    }

    @PostMapping("/")
    public String create(@ModelAttribute("form") CreateDocumentForm form) {
        DocumentInfo info = editorService.createDocumentWithPresence(form.getDocumentName(), form.getUserName());
        return "redirect:/doc/" + info.id();
    }

    @GetMapping("/doc/{id}")
    public String document(@PathVariable("id") UUID id, Model model) {
        DocumentInfo doc = editorService.getDocumentInfo(id);
        if (doc == null) {
            return "doc-not-found"; // nice UX instead of a stacktrace
        }
        model.addAttribute("doc", doc);
        return "document";
    }

    // --- DTOs / small model classes ---

    public static class CreateDocumentForm {
        private String documentName;
        private String userName;

        public String getDocumentName() { return documentName; }
        public void setDocumentName(String documentName) { this.documentName = documentName; }

        public String getUserName() { return userName; }
        public void setUserName(String userName) { this.userName = userName; }
    }


}
