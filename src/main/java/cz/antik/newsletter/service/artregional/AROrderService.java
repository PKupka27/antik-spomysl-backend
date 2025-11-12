package cz.antik.newsletter.service.artregional;


import java.util.List;

import cz.antik.newsletter.model.artregional.dto.AROrderDTO;

public interface AROrderService {

    AROrderDTO createOrder(AROrderDTO orderDTO);

    List<AROrderDTO> getAllOrders();
}