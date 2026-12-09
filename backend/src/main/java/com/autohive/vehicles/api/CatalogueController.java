package com.autohive.vehicles.api;

import com.autohive.common.api.ApiResponse;
import com.autohive.listings.dto.ListingDtos.ModelDto;
import com.autohive.listings.dto.ListingDtos.VariantDto;
import com.autohive.vehicles.repo.VehicleModelRepository;
import com.autohive.vehicles.repo.VehicleVariantRepository;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import java.util.UUID;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Catalogue")
@RestController
@RequestMapping("/api/v1/catalogue")
public class CatalogueController {

    private final VehicleModelRepository models;
    private final VehicleVariantRepository variants;

    public CatalogueController(VehicleModelRepository models, VehicleVariantRepository variants) {
        this.models = models;
        this.variants = variants;
    }

    @GetMapping("/brands/{slug}/models")
    @Transactional(readOnly = true)
    public ApiResponse<List<ModelDto>> models(@PathVariable String slug) {
        return ApiResponse.ok(models.findByBrandSlugOrderByName(slug).stream()
                .map(m -> new ModelDto(m.getId(), m.getName(), m.getSlug(), m.getBodyType())).toList());
    }

    @GetMapping("/models/{modelId}/variants")
    public ApiResponse<List<VariantDto>> variants(@PathVariable UUID modelId) {
        return ApiResponse.ok(variants.findByModelIdOrderByName(modelId).stream()
                .map(v -> new VariantDto(v.getId(), v.getName(), v.getFuelType(), v.getTransmission(), v.getEngineCc(),
                        v.getMileageKmpl(), v.getPowerPs(), v.getSeats())).toList());
    }
}
