package cz.antik.newsletter.model.common;

public class Dimension {

    private Long height;

    private Long width;

    private Long depth;

    public Dimension() {
    }

    public Dimension(Long height, Long width, Long depth) {
        this.height = height;
        this.width = width;
        this.depth = depth;
    }

    public Long getHeight() {
        return height;
    }

    public void setHeight(Long height) {
        this.height = height;
    }

    public Long getWidth() {
        return width;
    }

    public void setWidth(Long width) {
        this.width = width;
    }

    public Long getDepth() {
        return depth;
    }

    public void setDepth(Long depth) {
        this.depth = depth;
    }
}
