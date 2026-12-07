package com.example.bootstrap;

import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductController {
    private final ProductRepository productRepository;

    public ProductController(ProductRepository productRepository) {
        this.productRepository = productRepository;
    }

    @GetMapping
    public List<Product> getAllProducts() {
        return productRepository.findAll();
    }

    @GetMapping("/{id}")
    public Product getProductById(@PathVariable Integer id) {
        return productRepository.findById(id).orElse(null);
    }

    @PostMapping("/{id}/name")
    public Product setName(@PathVariable Integer id, @RequestBody String newName) {
        Product product = productRepository.findById(id).orElse(null);
        if (product != null) {
            product.setName(newName);
            return productRepository.save(product);
        }
        return null;
    }
}
