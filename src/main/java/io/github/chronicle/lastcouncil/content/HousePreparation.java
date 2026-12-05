package io.github.chronicle.lastcouncil.content;

import io.github.chronicle.lastcouncil.content.CouncilContent.GoalTemplate;
import io.github.chronicle.lastcouncil.content.CouncilContent.SecretKind;
import io.github.chronicle.lastcouncil.content.CouncilContent.SecretTemplate;
import io.github.chronicle.lastcouncil.house.HouseAssignment;
import io.github.chronicle.lastcouncil.house.HouseRoster;
import java.util.*;

/** World-local preparation. Only the authenticated owner receives the private choices. */
public record HousePreparation(long revision, long seed, long rosterRevision, long officeRevision,
                               String catalogue, Map<UUID,Draft> drafts, Set<UUID> candidates) {
    public HousePreparation {
        drafts=Map.copyOf(drafts);
        candidates=Set.copyOf(candidates);
        if(revision<0||rosterRevision<0||officeRevision<0||catalogue==null||!catalogue.matches("[0-9a-f]{64}")
                ||drafts.size()>32||!drafts.keySet().containsAll(candidates)
                ||!candidates.isEmpty()&&candidates.size()!=slots(drafts.size()))
            throw new IllegalArgumentException("Invalid House preparation record.");
    }

    public record Draft(String house, String houseSecret, String generalSecret, List<String> goals, boolean volunteer) {
        public Draft {
            Objects.requireNonNull(house);
            Objects.requireNonNull(houseSecret);
            Objects.requireNonNull(generalSecret);
            goals=List.copyOf(goals);
            if(house.isBlank()||house.length()>128||houseSecret.isBlank()||houseSecret.length()>256
                    ||generalSecret.isBlank()||generalSecret.length()>256||goals.size()>4
                    ||new HashSet<>(goals).size()!=goals.size()
                    ||goals.stream().anyMatch(id->id.isBlank()||id.length()>256))
                throw new IllegalArgumentException("Choose two secrets and distinct goals.");
        }
    }

    public boolean pinned(HouseRoster roster,long office,String content) {
        return rosterRevision==roster.revision()&&officeRevision==office&&catalogue.equals(content);
    }

    public HousePreparation rebase(HouseRoster roster,long office,String content) {
        if(pinned(roster,office,content))return this;
        var retained=new HashMap<UUID,Draft>();
        if(catalogue.equals(content))drafts.forEach((owner,draft)->{
            var assignment=roster.assignments().get(owner);
            if(assignment!=null&&assignment.houseId().equals(draft.house()))retained.put(owner,draft);
        });
        return new HousePreparation(Math.incrementExact(revision),seed,roster.revision(),office,content,retained,Set.of());
    }

    public HousePreparation withDraft(UUID owner,Draft draft) {
        var next=new HashMap<>(drafts);
        next.put(owner,draft);
        return new HousePreparation(Math.incrementExact(revision),seed,rosterRevision,officeRevision,catalogue,next,candidates);
    }

    public HousePreparation withCandidates(Set<UUID> result) {
        return new HousePreparation(Math.incrementExact(revision),seed,rosterRevision,officeRevision,catalogue,drafts,result);
    }

    public static int slots(int count) {return count>=16?5:count>=12?4:count>=6?3:0;}

    public static Set<UUID> drawCandidates(Set<UUID> houses,Set<UUID> volunteers,long seed) {
        int seats=slots(houses.size());
        if(seats==0||!houses.containsAll(volunteers))throw new IllegalArgumentException("At least six eligible Houses are required.");
        Random random=new Random(seed);
        var willing=new ArrayList<>(new TreeSet<>(volunteers));
        var others=new ArrayList<>(new TreeSet<>(houses));
        others.removeAll(volunteers);
        Collections.shuffle(willing,random);
        Collections.shuffle(others,random);
        var chosen=new LinkedHashSet<>(willing.subList(0,Math.min(seats,willing.size())));
        chosen.addAll(others.subList(0,seats-chosen.size()));
        return Set.copyOf(chosen);
    }

    public static HouseRoster candidateRoster(HouseRoster base,Set<UUID> slate) {
        var assignments=new HashMap<UUID,HouseAssignment>();
        base.assignments().forEach((owner,house)->assignments.put(owner,
                new HouseAssignment(owner,house.houseId(),house.councilMember(),house.councilMember()&&slate.contains(owner))));
        return new HouseRoster(base.revision(),assignments);
    }

    public static List<SecretTemplate> houseSecrets(CouncilContent content, HouseRoster roster,UUID owner) {
        return secrets(content,roster,owner,SecretKind.HOUSE);
    }

    private static List<SecretTemplate> secrets(CouncilContent content,HouseRoster roster,UUID owner,SecretKind kind) {
        var assignment=roster.assignments().get(owner);
        if(assignment==null)return List.of();
        return content.secrets().stream().filter(s->s.kind()==kind&&s.applicableHouseIds().contains(assignment.houseId())
                        &&HouseCastGenerator.usable(s.text(),roster.assignments().size()))
                .sorted(Comparator.comparing(SecretTemplate::id)).toList();
    }

    public static boolean canPair(SecretTemplate house,SecretTemplate general) {
        return !(house.positive()&&general.positive())&&!house.incompatibleSecretIds().contains(general.id())
                &&!general.incompatibleSecretIds().contains(house.id());
    }

    /** Deal one compatible option per House before distributing extras. */
    public Map<UUID,List<SecretTemplate>> shortlists(CouncilContent content,HouseRoster roster) {
        var owners=new ArrayList<>(new TreeSet<>(roster.assignments().keySet()));
        Collections.shuffle(owners,new Random(seed));
        var general=new LinkedHashMap<UUID,List<SecretTemplate>>();
        var preferred=new HashMap<UUID,List<SecretTemplate>>();
        var lists=new LinkedHashMap<UUID,List<SecretTemplate>>();
        for(UUID owner:owners) {
            var house=houseSecrets(content,roster,owner);
            var options=new ArrayList<>(secrets(content,roster,owner,SecretKind.GENERAL));
            options.removeIf(g->house.stream().noneMatch(h->canPair(h,g)));
            Collections.shuffle(options,new Random(seed^owner.getMostSignificantBits()^owner.getLeastSignificantBits()));
            general.put(owner,options);
            preferred.put(owner,options.stream().sorted(Comparator.comparing(g->!house.stream().allMatch(h->canPair(h,g)))).toList());
            lists.put(owner,new ArrayList<>());
        }
        var matched=new LinkedHashMap<String,UUID>();
        for(UUID owner:owners) match(owner,preferred,matched,new HashSet<>());
        matched.forEach((id,owner)->lists.get(owner).add(general.get(owner).stream().filter(s->s.id().equals(id)).findFirst().orElseThrow()));
        Set<String> used=new HashSet<>(matched.keySet());
        for(int round=1;round<3;round++)for(UUID owner:owners) {
            var list=lists.get(owner);
            if(list.size()>round)continue;
            general.get(owner).stream().filter(s->used.add(s.id())).findFirst().ifPresent(list::add);
        }
        return lists;
    }

    private static boolean match(UUID owner,Map<UUID,List<SecretTemplate>> choices,Map<String,UUID> matched,
                                 Set<String> seen) {
        for(var choice:choices.get(owner)) {
            String id=choice.id();
            if(!seen.add(id))continue;
            UUID previous=matched.get(id);
            if(previous==null||match(previous,choices,matched,seen)) {
                matched.put(id,owner);
                return true;
            }
        }
        return false;
    }

    public static List<SecretTemplate> selectedSecrets(CouncilContent content,HouseRoster roster,UUID owner,Draft draft) {
        var assignment=roster.assignments().get(owner);
        if(assignment==null||!assignment.houseId().equals(draft.house()))throw new IllegalArgumentException("Your House assignment changed.");
        var h=secret(secrets(content,roster,owner,SecretKind.HOUSE),draft.houseSecret());
        var g=secret(secrets(content,roster,owner,SecretKind.GENERAL),draft.generalSecret());
        if(h.positive()&&g.positive())throw new IllegalArgumentException("Choose at most one positive secret.");
        if(!canPair(h,g))throw new IllegalArgumentException("These secrets cannot be combined.");
        var result=List.of(h,g);
        for(var s:result) {
            var facts=new HashMap<>(HouseCastGenerator.legacyFacts(result));
            facts.putAll(s.facts());
            if(!HouseCastGenerator.legacyGoalBound(s.text(),facts))throw new IllegalArgumentException("These secrets have an unresolved variable.");
        }
        return result;
    }

    private static SecretTemplate secret(List<SecretTemplate> options,String id) {
        return options.stream().filter(s->s.id().equals(id)).findFirst()
                .orElseThrow(()->new IllegalArgumentException("Choose an available secret."));
    }

    public static List<GoalTemplate> goals(CouncilContent content,HouseRoster roster,UUID owner,List<SecretTemplate> secrets) {
        var facts=HouseCastGenerator.legacyFacts(secrets);
        return content.goals().stream().filter(g->HouseCastGenerator.eligibleGoal(g,roster,owner)
                &&HouseCastGenerator.legacyGoalBound(g.text(),facts)).toList();
    }
}
