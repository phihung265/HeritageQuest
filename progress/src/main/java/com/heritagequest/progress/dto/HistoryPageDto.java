package com.heritagequest.progress.dto;

import java.util.List;

/** Trang lịch sử trải nghiệm (phân trang). */
public class HistoryPageDto {

    private List<HistoryDto> items;
    private int page;
    private int size;
    private long totalElements;
    private int totalPages;

    public HistoryPageDto() {
    }

    public HistoryPageDto(List<HistoryDto> items, int page, int size, long totalElements, int totalPages) {
        this.items = items;
        this.page = page;
        this.size = size;
        this.totalElements = totalElements;
        this.totalPages = totalPages;
    }

    public List<HistoryDto> getItems() {
        return items;
    }

    public void setItems(List<HistoryDto> items) {
        this.items = items;
    }

    public int getPage() {
        return page;
    }

    public void setPage(int page) {
        this.page = page;
    }

    public int getSize() {
        return size;
    }

    public void setSize(int size) {
        this.size = size;
    }

    public long getTotalElements() {
        return totalElements;
    }

    public void setTotalElements(long totalElements) {
        this.totalElements = totalElements;
    }

    public int getTotalPages() {
        return totalPages;
    }

    public void setTotalPages(int totalPages) {
        this.totalPages = totalPages;
    }
}
