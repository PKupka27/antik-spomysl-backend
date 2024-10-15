package cz.antik.newsletter.service.artregional;

import org.springframework.stereotype.Service;

import cz.antik.newsletter.repository.artregional.ARAuthorRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class ARAuthorServiceImpl implements ARAuthorService {

    private final ARAuthorRepository authorRepository;
}
