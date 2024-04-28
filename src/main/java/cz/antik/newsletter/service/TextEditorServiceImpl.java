package cz.antik.newsletter.service;

import org.modelmapper.ModelMapper;
import org.springframework.stereotype.Service;
import cz.antik.newsletter.model.TextEditor;
import cz.antik.newsletter.model.TextEditorDAO;
import cz.antik.newsletter.repository.TextEditorRepository;


@Service
public class TextEditorServiceImpl implements TextEditorService {

    private TextEditorRepository textEditorRepository;

    private ModelMapper modelMapper;

    public TextEditorServiceImpl(TextEditorRepository textEditorRepository, ModelMapper modelMapper) {
        this.textEditorRepository = textEditorRepository;
        this.modelMapper = modelMapper;
    }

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
        TextEditor dto = modelMapper.map(textEditorDAO, TextEditor.class);
        return dto;
    }

    private TextEditorDAO convertDTOtoEntity(TextEditor textEditor) {
        TextEditorDAO dao = modelMapper.map(textEditor, TextEditorDAO.class);
        return dao;
    }
}
