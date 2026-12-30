package com.vistatec.ocelot.tm.okapi;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

import net.sf.okapi.common.resource.TextFragment;
import net.sf.okapi.tm.pensieve.common.TmHit;

import com.google.inject.Inject;
import com.vistatec.ocelot.config.JsonConfigService;
import com.vistatec.ocelot.config.json.TmManagement.TmConfig;
import com.vistatec.ocelot.segment.model.SegmentAtom;
import com.vistatec.ocelot.tm.TmMatch;
import com.vistatec.ocelot.tm.TmPenalizer;
import com.vistatec.ocelot.tm.TmService;

/**
 * Use Okapi Pensieve to search the Lucene index.
 */
public class OkapiTmService implements TmService {
    private final OkapiTmManager manager;
    private final TmPenalizer penalizer;
    private final JsonConfigService cfgService;

    @Inject
    public OkapiTmService(OkapiTmManager manager, TmPenalizer penalizer, JsonConfigService cfgService) {
        this.manager = manager;
        this.penalizer = penalizer;
        this.cfgService = cfgService;
    }

    /**
     * The fuzzy threshold is stored as a fraction (0.75), but Pensieve and the
     * concordance search take a percentage (75). Rounds, so 0.7f (stored as
     * 0.69999...) is 70, and keeps the result in 0..100.
     */
    public static int toPercent(double fraction) {
        long percent = Math.round(fraction * 100);
        return (int) Math.max(0, Math.min(100, percent));
    }

    @Override
    public List<TmMatch> getFuzzyTermMatches(List<SegmentAtom> segment) throws IOException {
        // Not while a TM is being created, changed or deleted.
        manager.indexLock.readLock().lock();
        try {
            Iterator<OkapiTmManager.TmPair> tmPairs = manager.getSeekers();
            int pensieveThreshold = toPercent(cfgService.getFuzzyThreshold());

            List<TmMatch> matches = new ArrayList<>();
            while (tmPairs.hasNext()) {
                OkapiTmManager.TmPair tmPair = tmPairs.next();
                if (checkTmEnabled(tmPair)) {
                    List<TmHit> results = tmPair.getSeeker().searchFuzzy(
                            new TextFragment(getSearchText(segment)),
                            pensieveThreshold, cfgService.getMaxResults(), null);

                    matches.addAll(convertOkapiTmHit(tmPair.getTmOrigin(), results));
                }
                tmPair.getSeeker().close();
            }
            return penalizer.applyPenalties(matches);
        } finally {
            manager.indexLock.readLock().unlock();
        }
    }

    @Override
    public List<TmMatch> getConcordanceMatches(List<SegmentAtom> segment) throws IOException {
        // Not while a TM is being created, changed or deleted.
        manager.indexLock.readLock().lock();
        try {
            Iterator<OkapiTmManager.TmPair> tmPairs = manager.getSeekers();
            int pensieveThreshold = toPercent(cfgService.getFuzzyThreshold());

            List<TmMatch> matches = new ArrayList<>();
            while(tmPairs.hasNext()) {
                OkapiTmManager.TmPair tmPair = tmPairs.next();
                if (checkTmEnabled(tmPair)) {
                    List<TmHit> results = tmPair.getSeeker().searchConcordance(
                            getSearchText(segment), pensieveThreshold,
                            cfgService.getMaxResults());

                    matches.addAll(convertOkapiTmHit(tmPair.getTmOrigin(), results));
                }
                tmPair.getSeeker().close();
            }
            return penalizer.applyPenalties(matches);
        } finally {
            manager.indexLock.readLock().unlock();
        }
    }

    public List<TmMatch> convertOkapiTmHit(String tmOrigin, List<TmHit> leverageResults) {
        List<TmMatch> matches = new ArrayList<>();
        for (TmHit hit : leverageResults) {
            matches.add(new PensieveTmMatch(tmOrigin, hit));
        }
        return matches;
    }

    private String getSearchText(List<SegmentAtom> segment) {
        StringBuilder searchText = new StringBuilder();
        for (SegmentAtom atom : segment) {
            searchText.append(atom.getData());
        }
        return searchText.toString();
    }

    private boolean checkTmEnabled(OkapiTmManager.TmPair tmPair) {
        TmConfig config = this.manager.fetchTm(tmPair.getTmOrigin());
        return config != null && config.isEnabled();
    }
}
