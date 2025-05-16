package cz.antik.newsletter.controller;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import cz.antik.newsletter.controller.common.BaseController;
import cz.antik.newsletter.model.common.ScannerPasswordDTO;
import cz.antik.newsletter.service.ScannerPasswordService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/scanner-password")
@RequiredArgsConstructor
public class ScannerPasswordController extends BaseController {
    private final ScannerPasswordService scannerPasswordService;

    @PostMapping
    public ScannerPasswordDTO savePassword(@RequestBody ScannerPasswordDTO dto) {
        return scannerPasswordService.createNewScannerPassword(dto);
    }
}