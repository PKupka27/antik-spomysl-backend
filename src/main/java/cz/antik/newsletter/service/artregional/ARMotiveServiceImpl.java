package cz.antik.newsletter.service.artregional;

import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.RequestMapping;

import cz.antik.newsletter.repository.artregional.ARMotiveRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARMotiveServiceImpl implements ARMotiveService {

    private final ARMotiveRepository arMotiveRepository;
}
