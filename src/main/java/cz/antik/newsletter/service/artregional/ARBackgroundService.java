package cz.antik.newsletter.service.artregional;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.artregional.ARBackgroundFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;

public interface ARBackgroundService {

    List<ARBackgroundDTO> getAllBackgrounds();

    ARBackgroundDTO createBackground(ARBackgroundDTO motiveDTO);

    void deleteBackgroundById(String id);

    ARBackgroundDTO editBackground(String id, ARBackgroundDTO backgroundDTO);

    Page<ARBackgroundDTO> search(ARBackgroundFilterInput filter, Pageable pageable, Sort sort);
}