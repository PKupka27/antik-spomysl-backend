package cz.antik.newsletter.service.artregional;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;

public interface ARMotiveService {

    List<ARMotiveDTO> getAllMotives();

    ARMotiveDTO createMotive(ARMotiveDTO motiveDTO);

    void deleteMotiveById(String id);

    ARMotiveDTO editMotive(String id, ARMotiveDTO motiveDTO);
}