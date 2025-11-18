package cz.antik.newsletter.controller.artregional;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import cz.antik.newsletter.model.artregional.dto.AROrderDTO;
import cz.antik.newsletter.service.artregional.AROrderService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/artregional/orders")
@RequiredArgsConstructor
public class AROrderController {

    private final AROrderService orderService;

    @GetMapping
    public List<AROrderDTO> getAllAuthors() {
        return orderService.getAllOrders();
    }


    @PostMapping
    public AROrderDTO createCategory(@RequestBody AROrderDTO orderDTO) {
        return orderService.createOrder(orderDTO);
    }

}