package tech.kayys.manazir.media.transcode;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** Immutable, validated sequence of typed video filters. */
public record FilterGraph(List<VideoFilter> videoFilters) {
    public FilterGraph {
        videoFilters = List.copyOf(Objects.requireNonNull(videoFilters, "videoFilters"));
        if (videoFilters.size() > 16) throw new IllegalArgumentException("at most 16 filters are supported");
        if (videoFilters.stream().anyMatch(Objects::isNull)) throw new IllegalArgumentException("filters must not contain null");
    }
    public static FilterGraph empty() { return new FilterGraph(List.of()); }
    public String toFfmpegExpression() {
        return videoFilters.stream().map(VideoFilter::toFfmpegExpression).collect(Collectors.joining(","));
    }
    public boolean isEmpty() { return videoFilters.isEmpty(); }
}
