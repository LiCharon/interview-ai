package com.interviewai.common;

import java.io.Serializable;
import java.util.List;

/**
 * 分页响应统一封装
 *
 * @param <T> 数据列表类型
 */
public class PageResult<T> implements Serializable {

    private long total;      // 总记录数
    private long pages;      // 总页数
    private long current;    // 当前页
    private long size;       // 每页大小
    private List<T> records; // 数据列表

    public PageResult() {}

    public PageResult(long total, long pages, long current, long size, List<T> records) {
        this.total = total;
        this.pages = pages;
        this.current = current;
        this.size = size;
        this.records = records;
    }

    public static <T> PageResult<T> of(long total, long pages, long current, long size, List<T> records) {
        return new PageResult<>(total, pages, current, size, records);
    }

    // ============ Getter/Setter ============

    public long getTotal() { return total; }
    public void setTotal(long total) { this.total = total; }
    public long getPages() { return pages; }
    public void setPages(long pages) { this.pages = pages; }
    public long getCurrent() { return current; }
    public void setCurrent(long current) { this.current = current; }
    public long getSize() { return size; }
    public void setSize(long size) { this.size = size; }
    public List<T> getRecords() { return records; }
    public void setRecords(List<T> records) { this.records = records; }
}
