package cz.antik.newsletter.service.artregional;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARBackgroundDTO;

public interface ARBackgroundService {

    List<ARBackgroundDTO> getAllBackgrounds();

    ARBackgroundDTO createBackground(ARBackgroundDTO motiveDTO);

    void deleteBackgroundById(String id);

    ARBackgroundDTO editBackground(String id, ARBackgroundDTO backgroundDTO);
}