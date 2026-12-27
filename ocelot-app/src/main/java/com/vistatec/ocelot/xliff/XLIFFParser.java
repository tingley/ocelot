package com.vistatec.ocelot.xliff;

import com.vistatec.ocelot.segment.model.OcelotSegment;

import java.io.File;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

public interface XLIFFParser {
    public List<OcelotSegment> parse(File xliffFile) throws IOException;

    public String getSourceLang();

    public String getTargetLang();
    
    public String getOriginalFileName();

    /**
     * Review time recorded in the file by earlier Ocelot sessions, if the
     * format supports it. Valid after {@link #parse}.
     */
    default Optional<Duration> getRecordedReviewTime() {
        return Optional.empty();
    }
}
