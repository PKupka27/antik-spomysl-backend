package cz.antik.newsletter.service;

import cz.antik.newsletter.model.common.ScannerPasswordDTO;

public interface ScannerPasswordService {

    ScannerPasswordDTO findNewestScannerPassword();

    ScannerPasswordDTO createNewScannerPassword(ScannerPasswordDTO scannerPasswordDTO);
}