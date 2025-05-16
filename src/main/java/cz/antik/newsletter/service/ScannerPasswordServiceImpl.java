package cz.antik.newsletter.service;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.model.common.ScannerPasswordDAO;
import cz.antik.newsletter.model.common.ScannerPasswordDTO;
import cz.antik.newsletter.model.mappers.ScannerPasswordMapper;
import cz.antik.newsletter.repository.ScannerPasswordRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ScannerPasswordServiceImpl implements ScannerPasswordService {

    private final ScannerPasswordRepository passwordRepository;

    private final ScannerPasswordMapper mapper;


    public ScannerPasswordDTO convertToDTO(ScannerPasswordDAO scannerPasswordDAO) {
        return mapper.toDTO(scannerPasswordDAO);
    }

    public ScannerPasswordDAO convertToDAO(ScannerPasswordDTO scannerPasswordDTO) {
        return mapper.toDAO(scannerPasswordDTO);
    }


    @Override
    public ScannerPasswordDTO findNewestScannerPassword() {
        return convertToDTO(passwordRepository.findFirstByOrderByDateCreatedDesc());
    }

    @Override
    public ScannerPasswordDTO createNewScannerPassword(ScannerPasswordDTO scannerPasswordDTO) {
        var dao = convertToDAO(scannerPasswordDTO);
        return convertToDTO(passwordRepository.save(dao));
    }
}