package com.autohive.listings.service;

import com.autohive.listings.domain.ListingStatus;
import com.autohive.listings.domain.SaleListing;
import com.autohive.listings.dto.ListingDtos.ListingFilter;
import com.autohive.vehicles.domain.Vehicle;
import com.autohive.vehicles.domain.VehicleBrand;
import com.autohive.vehicles.domain.VehicleModel;
import com.autohive.vehicles.domain.VehicleVariant;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.data.jpa.domain.Specification;

/** Builds the public buy-side search query. Only ACTIVE listings are ever visible here. */
final class ListingSpecifications {

    private ListingSpecifications() {}

    @SuppressWarnings("unchecked")
    static Specification<SaleListing> publicSearch(ListingFilter f) {
        return (root, query, cb) -> {
            boolean counting = query.getResultType() == Long.class || query.getResultType() == long.class;
            // Fetch the whole vehicle chain in list queries (avoids N+1). Plain joins for the count query.
            Join<SaleListing, Vehicle> v;
            Join<Vehicle, VehicleVariant> var;
            Join<VehicleVariant, VehicleModel> model;
            Join<VehicleModel, VehicleBrand> brand;
            if (counting) {
                v = root.join("vehicle");
                var = v.join("variant");
                model = var.join("model");
                brand = model.join("brand");
            } else {
                v = (Join<SaleListing, Vehicle>) (Object) root.fetch("vehicle", JoinType.INNER);
                var = (Join<Vehicle, VehicleVariant>) (Object) v.fetch("variant", JoinType.INNER);
                model = (Join<VehicleVariant, VehicleModel>) (Object) var.fetch("model", JoinType.INNER);
                brand = (Join<VehicleModel, VehicleBrand>) (Object) model.fetch("brand", JoinType.INNER);
            }
            List<Predicate> p = new ArrayList<>();
            p.add(cb.equal(root.get("status"), ListingStatus.ACTIVE));

            if (f.q() != null && !f.q().isBlank()) {
                for (String token : f.q().trim().toLowerCase(Locale.ROOT).split("\\s+")) {
                    String like = "%" + escape(token) + "%";
                    p.add(cb.or(
                            cb.like(cb.lower(root.get("title")), like, '\\'),
                            cb.like(cb.lower(root.get("city")), like, '\\'),
                            cb.like(cb.lower(root.get("locality")), like, '\\'),
                            cb.like(cb.lower(model.get("name")), like, '\\'),
                            cb.like(cb.lower(brand.get("name")), like, '\\')));
                }
            }
            if (notEmpty(f.brands())) {
                p.add(brand.get("slug").in(f.brands()));
            }
            if (f.model() != null && !f.model().isBlank()) {
                p.add(cb.equal(model.get("slug"), f.model()));
            }
            if (f.minPrice() != null) {
                p.add(cb.greaterThanOrEqualTo(root.get("askingPrice"), f.minPrice()));
            }
            if (f.maxPrice() != null) {
                p.add(cb.lessThanOrEqualTo(root.get("askingPrice"), f.maxPrice()));
            }
            if (f.minYear() != null) {
                p.add(cb.greaterThanOrEqualTo(v.get("manufactureYear"), f.minYear()));
            }
            if (f.maxYear() != null) {
                p.add(cb.lessThanOrEqualTo(v.get("manufactureYear"), f.maxYear()));
            }
            if (f.maxKm() != null) {
                p.add(cb.lessThanOrEqualTo(v.get("kmDriven"), f.maxKm()));
            }
            if (f.maxOwners() != null) {
                p.add(cb.lessThanOrEqualTo(v.get("ownersCount"), f.maxOwners()));
            }
            if (notEmpty(f.fuels())) {
                p.add(var.get("fuelType").in(f.fuels()));
            }
            if (notEmpty(f.transmissions())) {
                p.add(var.get("transmission").in(f.transmissions()));
            }
            if (notEmpty(f.bodyTypes())) {
                p.add(model.get("bodyType").in(f.bodyTypes()));
            }
            if (f.city() != null && !f.city().isBlank()) {
                p.add(cb.equal(cb.lower(root.get("city")), f.city().trim().toLowerCase(Locale.ROOT)));
            }
            return cb.and(p.toArray(new Predicate[0]));
        };
    }

    private static boolean notEmpty(List<?> l) {
        return l != null && !l.isEmpty();
    }

    private static String escape(String s) {
        return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    @SuppressWarnings("unused")
    private static void unused(CriteriaBuilder cb) {}
}
