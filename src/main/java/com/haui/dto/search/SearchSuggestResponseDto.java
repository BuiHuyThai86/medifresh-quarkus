package com.haui.dto.search;

import java.util.ArrayList;
import java.util.List;

public class SearchSuggestResponseDto {
    public List<String> keywords = new ArrayList<>();
    public List<String> categories = new ArrayList<>();
    public List<ProductSuggestDto> products = new ArrayList<>();

    public SearchSuggestResponseDto() {
    }

    public SearchSuggestResponseDto(List<String> keywords, List<String> categories, List<ProductSuggestDto> products) {
        this.keywords = keywords != null ? keywords : new ArrayList<>();
        this.categories = categories != null ? categories : new ArrayList<>();
        this.products = products != null ? products : new ArrayList<>();
    }

    public static class ProductSuggestDto {
        public Integer id;
        public String name;
        public String price;
        public String image;

        public ProductSuggestDto() {
        }

        public ProductSuggestDto(Integer id, String name, String price, String image) {
            this.id = id;
            this.name = name;
            this.price = price;
            this.image = image;
        }
    }
}

