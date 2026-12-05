package io.github.chronicle.lastcouncil.content;

import io.github.chronicle.lastcouncil.content.HousePreparation.Draft;
import io.github.chronicle.lastcouncil.house.HouseAssignment;
import io.github.chronicle.lastcouncil.house.HouseRoster;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class HousePreparationTest {
    private static final String CATALOGUE="b".repeat(64);

    private static CouncilContent stock() throws Exception {
        try(var in=HousePreparationTest.class.getResourceAsStream("/data/last_council/chronicle/houses.json")) {
            return CouncilContentJson.decode(in.readAllBytes());
        }
    }

    private static HouseRoster roster(CouncilContent content,int count) {
        var ids=content.houses().keySet().stream().sorted().limit(count).toList();
        var assigned=new LinkedHashMap<UUID,HouseAssignment>();
        for(int i=0;i<ids.size();i++) {
            UUID id=new UUID(0,i+1);
            assigned.put(id,new HouseAssignment(id,ids.get(i),true,false));
        }
        return new HouseRoster(5,assigned);
    }

    @Test void stockOffersFiveHouseSecretsAndThreeStableDistinctGeneralSecrets() throws Exception {
        var content=stock();
        assertEquals(CouncilContent.SecretDrawMode.PLAYER_CHOICE,content.drawRules().secretDrawMode());
        assertEquals(content,CouncilContentJson.decode(CouncilContentJson.encode(content)));
        var roster=roster(content,16);
        var state=new HousePreparation(0,127L,5,0,CATALOGUE,Map.of(),Set.of());
        var offers=state.shortlists(content,roster);
        var ids=new HashSet<String>();
        for(UUID owner:roster.assignments().keySet()) {
            var house=HousePreparation.houseSecrets(content,roster,owner);
            assertEquals(5,house.size());
            var general=offers.get(owner);
            assertEquals(3,general.size());
            general.forEach(secret->assertTrue(ids.add(secret.id())));
            assertTrue(house.stream().allMatch(h->general.stream().anyMatch(g->HousePreparation.canPair(h,g))));
        }
        assertEquals(48,ids.size());
        var first=roster.assignments().values().iterator().next();
        var h=HousePreparation.houseSecrets(content,roster,first.owner()).getFirst();
        assertEquals(offers,state.withDraft(first.owner(),new Draft(first.houseId(),h.id(),offers.get(first.owner()).getFirst().id(),List.of(),false)).shortlists(content,roster));
    }

    @Test void capsPositiveSecretsAndIssuesTheChosenPapers(@TempDir Path home) throws Exception {
        var content=stock();
        var roster=roster(content,6);
        var chosenCandidates=HousePreparation.drawCandidates(roster.assignments().keySet(),Set.of(new UUID(0,1)),811);
        var election=HousePreparation.candidateRoster(roster,chosenCandidates);
        var state=new HousePreparation(0,573L,5,0,CATALOGUE,Map.of(),Set.of());
        var offers=state.shortlists(content,roster);
        for(var house:roster.assignments().values()) {
            var specific=HousePreparation.houseSecrets(content,roster,house.owner()).stream().filter(s->!s.positive()).findFirst().orElseThrow();
            var general=offers.get(house.owner()).stream().filter(s->HousePreparation.canPair(specific,s)).findFirst().orElseThrow();
            var goals=HousePreparation.goals(content,election,house.owner(),List.of(specific,general)).stream()
                    .limit(content.goalsPerHouse()).map(CouncilContent.GoalTemplate::id).toList();
            var draft=new Draft(house.houseId(),specific.id(),general.id(),goals,false);
            assertEquals(List.of(specific,general),HousePreparation.selectedSecrets(content,roster,house.owner(),draft));
            state=state.withDraft(house.owner(),draft);
            var positiveSpecific=HousePreparation.houseSecrets(content,roster,house.owner()).stream().filter(CouncilContent.SecretTemplate::positive).findFirst().orElseThrow();
            var positiveGeneral=content.secrets().stream().filter(s->s.kind()==CouncilContent.SecretKind.GENERAL&&s.positive()).findFirst().orElseThrow();
            var twoPositives=new Draft(house.houseId(),positiveSpecific.id(),positiveGeneral.id(),goals,false);
            assertThrows(IllegalArgumentException.class,()->HousePreparation.selectedSecrets(content,roster,house.owner(),twoPositives));
        }
        state=state.withCandidates(chosenCandidates);
        var store=new HousePreparationStore(home);
        assertNull(store.load());
        store.save(state);
        assertEquals(state,new HousePreparationStore(home).load());
        var cast=HouseCastGenerator.generateChosen(content,election,state.seed(),state.drafts());
        assertEquals(cast,HouseCastGenerator.generateChosen(content,election,state.seed(),state.drafts()));
        assertEquals(12,cast.usedSecretIds().size());
        for(var draft:state.drafts().values()){
            assertTrue(cast.usedSecretIds().containsAll(Set.of(draft.houseSecret(),draft.generalSecret())));
        }
        cast.papers().values().forEach(papers->{assertEquals(2,papers.secrets().size());assertEquals(2,papers.goals().size());});
        var changed=new HouseRoster(6,roster.assignments());
        assertTrue(state.rebase(changed,0,CATALOGUE).candidates().isEmpty());
        assertEquals(state.drafts(),state.rebase(changed,0,CATALOGUE).drafts());
    }

    @Test void slateHonoursVolunteerPriorityAtEveryBoundary() {
        for(int n:List.of(6,11,12,15,16)) {
            var houses=new TreeSet<UUID>();
            for(int i=0;i<n;i++)houses.add(new UUID(0,i));
            int expected=n>=16?5:n>=12?4:3;
            assertEquals(expected,HousePreparation.slots(n));
            var volunteers=Set.of(houses.first());
            var shortDraw=HousePreparation.drawCandidates(houses,volunteers,4);
            assertEquals(expected,shortDraw.size());
            assertTrue(shortDraw.containsAll(volunteers));
            var crowded=new TreeSet<>(houses);
            crowded.remove(houses.last());
            var longDraw=HousePreparation.drawCandidates(houses,crowded,5);
            assertEquals(expected,longDraw.size());
            assertTrue(crowded.containsAll(longDraw));
            var exact=Set.copyOf(houses.stream().limit(expected).toList());
            assertEquals(exact,HousePreparation.drawCandidates(houses,exact,6));
        }
        assertEquals(0,HousePreparation.slots(5));
        assertThrows(IllegalArgumentException.class,()->HousePreparation.drawCandidates(Set.of(new UUID(0,1)),Set.of(),9));
    }
}
