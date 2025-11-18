package cz.antik.newsletter.model.mappers;

import org.mapstruct.Mapper;

import cz.antik.newsletter.model.common.ScannerPasswordDAO;
import cz.antik.newsletter.model.common.ScannerPasswordDTO;

@Mapper(componentModel = "spring")
public interface ScannerPasswordMapper {

    ScannerPasswordDTO toDTO(ScannerPasswordDAO scannerPasswordDAO);
    ScannerPasswordDAO toDAO(ScannerPasswordDTO arMotiveDTO);
}