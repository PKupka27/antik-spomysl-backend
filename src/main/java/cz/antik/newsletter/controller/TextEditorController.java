package cz.antik.newsletter.controller;


import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.TextEditor;
import cz.antik.newsletter.service.TextEditorService;

import jakarta.mail.MessagingException;

@RestController
@RequestMapping("/text-editor")
public class TextEditorController extends BaseController {

    private TextEditorService textEditorService;

    public TextEditorController(TextEditorService textEditorService) {
        this.textEditorService = textEditorService;
    }

    @PostMapping
    public TextEditor addEmail(@RequestBody TextEditor textEditor) throws MessagingException {
        return textEditorService.saveText(textEditor);
    }

    @GetMapping("/{key}")
    public TextEditor getByKey(@PathVariable String key) {
        return textEditorService.findByKey(key);
    }


}
