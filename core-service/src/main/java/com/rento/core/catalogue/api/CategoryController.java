package com.rento.core.catalogue.api;

import com.rento.core.catalogue.service.CatalogueService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
public class CategoryController {

    private final CatalogueService catalogueService;

    public CategoryController(CatalogueService catalogueService) {
        this.catalogueService = catalogueService;
    }

    @GetMapping
    public List<CatalogueDtos.CategoryResponse> list(@RequestParam(defaultValue = "true") boolean activeOnly) {
        return catalogueService.listCategories(activeOnly);
    }

    @GetMapping("/{id}")
    public CatalogueDtos.CategoryResponse get(@PathVariable String id) {
        return catalogueService.getCategory(id);
    }
}
