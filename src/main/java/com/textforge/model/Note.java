package com.textforge.model;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class Note {
    private String id;
    private String title;
    private String folderId;
    private String typedContent;
    private String inkDocumentId;
    private List<String> tags;
    private boolean favorite;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public Note() {
        this.tags = new ArrayList<>();
    }

    public Note(String id, String title, String folderId, String typedContent, String inkDocumentId,
                List<String> tags, boolean favorite, LocalDateTime createdAt, LocalDateTime updatedAt) {
        this.id = id;
        this.title = title;
        this.folderId = folderId;
        this.typedContent = typedContent;
        this.inkDocumentId = inkDocumentId;
        this.tags = tags != null ? tags : new ArrayList<>();
        this.favorite = favorite;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getFolderId() {
        return folderId;
    }

    public void setFolderId(String folderId) {
        this.folderId = folderId;
    }

    public String getTypedContent() {
        return typedContent;
    }

    public void setTypedContent(String typedContent) {
        this.typedContent = typedContent;
    }

    public String getInkDocumentId() {
        return inkDocumentId;
    }

    public void setInkDocumentId(String inkDocumentId) {
        this.inkDocumentId = inkDocumentId;
    }

    public List<String> getTags() {
        return tags;
    }

    public void setTags(List<String> tags) {
        this.tags = tags != null ? tags : new ArrayList<>();
    }

    public boolean isFavorite() {
        return favorite;
    }

    public void setFavorite(boolean favorite) {
        this.favorite = favorite;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }
}
