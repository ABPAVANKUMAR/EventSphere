package com.eventsphere.service;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

@Service
public class CampusXPService {
    private static final List<Rank> RANKS=List.of(
            new Rank("Explorer",0),
            new Rank("Innovator",500),
            new Rank("Champion",1500),
            new Rank("Legend",3000));

    public Progress progress(int experience) {
        int total=Math.max(0,experience);
        int rankIndex=0;
        for(int index=1;index<RANKS.size();index++) {
            if(total<RANKS.get(index).minimumXp()) break;
            rankIndex=index;
        }
        Rank current=RANKS.get(rankIndex);
        Integer nextThreshold=rankIndex+1<RANKS.size()?RANKS.get(rankIndex+1).minimumXp():null;
        int progressPercent=nextThreshold==null?100
                :(int)Math.round((total-current.minimumXp())*100.0/(nextThreshold-current.minimumXp()));
        List<String> badges=new ArrayList<>();
        for(int index=0;index<=rankIndex;index++)
            badges.add(RANKS.get(index).name());
        return new Progress(total,current.name(),nextThreshold,
                nextThreshold==null?0:Math.max(0,nextThreshold-total),progressPercent,badges);
    }

    private record Rank(String name,int minimumXp) {}
    public record Progress(int totalXp,String rank,Integer nextRankXp,int xpToNextRank,
                           int progressPercent,List<String> badges) {}
}
