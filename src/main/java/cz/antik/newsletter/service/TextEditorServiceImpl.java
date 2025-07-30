package cz.antik.newsletter.service;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.antik.TextEditor;
import cz.antik.newsletter.model.antik.TextEditorDAO;
import cz.antik.newsletter.model.mappers.TextEditorMapper;
import cz.antik.newsletter.repository.TextEditorRepository;

import lombok.RequiredArgsConstructor;


@Service
@RequiredArgsConstructor
public class TextEditorServiceImpl implements TextEditorService {

    private final TextEditorRepository textEditorRepository;

    private final TextEditorMapper textEditorMapper;

    @Override
    public TextEditor findByKey(String key) {
        return convertEntityToDTO(textEditorRepository.findByKey(key));
    }

    @Override
    public TextEditor saveText(TextEditor textEditor) {
        TextEditorDAO textEditorDAO = textEditorRepository.findByKey(textEditor.getKey());
        if(textEditorDAO != null) {
            textEditorDAO.setContent(textEditor.getContent());
            return convertEntityToDTO(textEditorRepository.save(textEditorDAO));
        } else {
            return convertEntityToDTO(textEditorRepository.save(convertDTOtoEntity(textEditor)));
        }
    }

    private TextEditor convertEntityToDTO(TextEditorDAO textEditorDAO) {
        return textEditorMapper.toDTO(textEditorDAO);
    }

    private TextEditorDAO convertDTOtoEntity(TextEditor textEditor) {
        return textEditorMapper.toDAO(textEditor);
    }
}