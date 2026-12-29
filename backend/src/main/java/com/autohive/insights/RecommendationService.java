package com.autohive.insights;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.dto.ListingDtos.ListingSummary;
import com.autohive.listings.repo.SaleListingRepository;
import com.autohive.listings.service.ListingMapper;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
/**
 * "Recommended for you": content-based, from the cars a user saved. It scores active cars on shared body type, brand, fuel and price band,
 * and explains what it used. With no saved cars there is nothing to personalise from, so it returns an empty list (no pretending).
 * No behavioural tracking or model is involved.
 */
@Service
public class RecommendationService {
    public record Recommendations(boolean personalised, String basedOn, List<ListingSummary> items) {}
    private static final int POOL = 300;
    private final JdbcTemplate jdbc;
    private final SaleListingRepository listings;
    private final ListingMapper mapper;
    public RecommendationService(JdbcTemplate jdbc, SaleListingRepository listings, ListingMapper mapper) {
        this.jdbc = jdbc;
        this.listings = listings;
        this.mapper = mapper;
    }
    @Transactional(readOnly = true)
    public Recommendations forUser(UUID userId, int limit) {
        List<UUID> savedIds = jdbc.queryForList("select listing_id from favourites where user_id = ?", UUID.class, userId);
        if (savedIds.isEmpty()) {
            return new Recommendations(false, null, List.of());
        }
        List<SaleListing> saved = listings.findAllWithVehicle(savedIds);
        Map<Object, Integer> body = new HashMap<>();
        Map<Object, Integer> fuel = new HashMap<>();
        Map<UUID, Integer> brand = new HashMap<>();
        List<BigDecimal> prices = new ArrayList<>();
        for (SaleListing s : saved) {
            var va = s.getVehicle().getVariant();
            body.merge(va.getModel().getBodyType(), 1, Integer::sum);
            fuel.merge(va.getFuelType(), 1, Integer::sum);
            brand.merge(va.getModel().getBrand().getId(), 1, Integer::sum);
            prices.add(s.getAskingPrice());
        }
        prices.sort(Comparator.naturalOrder());
        BigDecimal median = prices.get(prices.size() / 2);
        BigDecimal lo = median.multiply(new BigDecimal("0.7"));
        BigDecimal hi = median.multiply(new BigDecimal("1.4"));
        Set<UUID> exclude = new HashSet<>(savedIds);
        record Scored(SaleListing l, int score) {}
        List<Scored> scored = listings.activeNotOwnedBy(userId, PageRequest.of(0, POOL)).stream().filter(l -> !exclude.contains(l.getId())).map(l -> {
            var va = l.getVehicle().getVariant();
            int score = 0;
            if (body.containsKey(va.getModel().getBodyType())) score += 3;
            if (brand.containsKey(va.getModel().getBrand().getId())) score += 2;
            if (fuel.containsKey(va.getFuelType())) score += 1;
            if (l.getAskingPrice().compareTo(lo) >= 0 && l.getAskingPrice().compareTo(hi) <= 0) score += 2;
            return new Scored(l, score);
        }).filter(s -> s.score() >= 3).sorted(Comparator.comparingInt(Scored::score).reversed()).limit(Math.min(Math.max(limit, 1), 12)).toList();
        String topBody = body.entrySet().stream().max(Map.Entry.comparingByValue()).map(e -> String.valueOf(e.getKey()).toLowerCase().replace('_', ' ')).orElse("");
        String basedOn = "your " + saved.size() + " saved " + (saved.size() == 1 ? "car" : "cars") + ": mostly " + topBody + ", around "
                + "₹" + median.divide(BigDecimal.valueOf(100000), 1, java.math.RoundingMode.HALF_UP).toPlainString() + " lakh";
        return new Recommendations(true, basedOn, mapper.toSummaries(scored.stream().map(Scored::l).collect(Collectors.toList())));
    }
}
