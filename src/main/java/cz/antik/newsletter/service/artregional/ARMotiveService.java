package cz.antik.newsletter.service.artregional;

import java.util.List;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import cz.antik.newsletter.model.artregional.ARMotiveFilterInput;
import cz.antik.newsletter.model.artregional.dto.ARMotiveDTO;

public interface ARMotiveService {

    List<ARMotiveDTO> getAllMotives();

    ARMotiveDTO createMotive(ARMotiveDTO motiveDTO);

    void deleteMotiveById(String id);

    ARMotiveDTO editMotive(String id, ARMotiveDTO motiveDTO);

    Page<ARMotiveDTO> search(ARMotiveFilterInput filter, Pageable pageable, Sort sort);
}