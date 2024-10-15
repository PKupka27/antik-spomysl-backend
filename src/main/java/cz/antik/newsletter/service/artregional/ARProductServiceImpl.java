package cz.antik.newsletter.service.artregional;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

import cz.antik.newsletter.model.artregional.dao.ARProductDAO;
import cz.antik.newsletter.model.artregional.dto.ARProductDTO;
import cz.antik.newsletter.model.artregional.mappers.ARProductMapper;
import cz.antik.newsletter.repository.artregional.ARProductRepository;

import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
@Service
public class ARProductServiceImpl implements ARProductService {

    private final ARProductRepository arProductRepository;
    private final ARProductMapper arProductMapper;


    @Override
    public List<ARProductDTO> findARProductByCategory(String category) {
        return List.of();
    }

    @Override
    public ARProductDTO findByCustomId(String customId) {
        return null;
    }

    @Override
    public ARProductDTO findById(String id) {
        return null;
    }

    @Override
    public ResponseEntity<Map<String, Object>> getFilteredPageableProducts(String searchedValue, String searchType, int page, int size, boolean fromAdmin) {
        return null;
    }

    @Override
    public ARProductDTO saveProduct(ARProductDTO product) {
        return null;
    }


    public ARProductDTO convertToDTO(ARProductDAO arProductDAO) {
        return arProductMapper.toDTO(arProductDAO);
    }

    public ARProductDAO convertToDAO(ARProductDTO arProductDTO) {
        return arProductMapper.toDAO(arProductDTO);
    }
}
