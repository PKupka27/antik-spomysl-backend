package cz.antik.newsletter.service.artregional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

import cz.antik.newsletter.model.artregional.dto.AROrderDTO;
import cz.antik.newsletter.model.artregional.mappers.AROrderMapper;
import cz.antik.newsletter.repository.artregional.AROrderRepository;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AROrderServiceImpl implements AROrderService {

    Logger logger = LoggerFactory.getLogger(ARMotiveServiceImpl.class);

    private final AROrderRepository arOrderRepository;
    private final AROrderMapper arOrderMapper;

    @Override
    public AROrderDTO createOrder(AROrderDTO orderDTO) {
        logger.info("Creating new AR order for {}", orderDTO.getName());
        var newOrder = arOrderMapper.toDAO(orderDTO);
        return arOrderMapper.toDTO(arOrderRepository.save(newOrder));
    }

    @Override
    public List<AROrderDTO> getAllOrders() {
        return arOrderRepository.findAll().stream()
            .map(arAuthorDAO -> arOrderMapper.toDTO(arAuthorDAO)).collect(Collectors.toList());

    }
}