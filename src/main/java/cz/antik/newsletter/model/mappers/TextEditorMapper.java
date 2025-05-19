package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;
import cz.antik.newsletter.model.TextEditor;
import cz.antik.newsletter.model.TextEditorDAO;

@Mapper(componentModel = "spring")
public interface TextEditorMapper {
    TextEditor toDTO(TextEditorDAO dao);
    TextEditorDAO toDAO(TextEditor dto);
}