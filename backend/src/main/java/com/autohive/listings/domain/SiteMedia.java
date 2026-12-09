package com.autohive.listings.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "site_media")
@Getter
@Setter
@NoArgsConstructor
public class SiteMedia {
    @Id
    @Column(name = "media_key")
    private String key;

    private String url;

    @Column(name = "thumb_url")
    private String thumbUrl;

    private String author;
    private String license;

    @Column(name = "license_url")
    private String licenseUrl;

    @Column(name = "source_url")
    private String sourceUrl;

    private String alt;
}
