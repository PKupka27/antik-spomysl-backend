package cz.antik.newsletter.service;


import cz.antik.newsletter.model.antik.TextEditor;

public interface TextEditorService {

    TextEditor findByKey(String key);

    TextEditor saveText(TextEditor textEditorDAO);
}