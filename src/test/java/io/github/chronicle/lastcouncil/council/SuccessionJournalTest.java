package io.github.chronicle.lastcouncil.council;

import com.google.gson.JsonParser;
import io.github.chronicle.core.ballots.*;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static io.github.chronicle.lastcouncil.council.ProceedingsServiceTest.*;
import static org.junit.jupiter.api.Assertions.*;

class SuccessionJournalTest {
    private static final String HA="c:a", HB="c:b", HC="c:c", HD="c:d";
    private static final Map<String,String> THREE=Map.of(HA,"A",HB,"B",HC,"C");
    private static final ProceedingsService.ProgressionGate ALLOW=new ProceedingsService.ProgressionGate() {
        public void beforeRegency(int meeting) { }
        public void beforeMeetingClose(int meeting) { }
    };
    private record Fixture(Repo repo, Ballots ledger, ProceedingsService service) { }
    private static Fixture fixture(ProceedingsService.ProgressionGate gate) throws Exception {
        Repo repo=new Repo(); Ballots ledger=new Ballots();
        ProceedingsService s=service(repo,ledger,gate); s.region(REGION.id()); s.openMeeting();
        return new Fixture(repo,ledger,s);
    }
    private static ProceedingsService service(Repo repo,Ballots ledger,ProceedingsService.ProgressionGate gate) throws Exception {
        return new ProceedingsService(repo,new BallotService(ledger,Clock.systemUTC()),Clock.systemUTC(),gate);
    }
    private static Set<String> options(Ballot ballot) {
        Set<String> ids=new HashSet<>(); ballot.definition().options().forEach(o->ids.add(o.id())); return ids;
    }
    @Test void openingVoidReplacementAndLaterMeetingKeepLockedSlate() throws Exception {
        var f=fixture(ALLOW);var s=f.service();
        assertThrows(IllegalStateException.class,()->s.openRegency(HOST,REGION,ELECTORS,Map.of(HA,"A")));
        Ballot first=s.openRegency(HOST,REGION,ELECTORS,THREE);
        assertEquals(BallotVisibility.SECRET,first.definition().visibility());
        assertEquals(Set.of(HA,HB,HC,"abstain"),options(first));assertEquals(2,first.definition().threshold());
        s.voidBallot(first.definition().id(),HOST,"Wrong electorate");
        assertThrows(IllegalStateException.class,()->s.withdrawCandidate(HA,HOST,"Cannot change replacement slate"));
        Ballot second=s.openRegency(HOST,REGION,Map.of(HA,ELECTORS.get(HA)),Map.of(HA,"A",HB,"B",HC,"C",HD,"D"));
        assertNotEquals(first.definition().id(),second.definition().id());assertEquals(1,second.definition().threshold());
        assertEquals(Set.of(HA,HB,HC,"abstain"),options(second));
        s.close(second.definition().id(),HOST);
        assertEquals(THREE.keySet(),s.state().succession().remaining());
        UUID motion=s.state().attempts().get(second.definition().id()).motion();
        assertThrows(IllegalStateException.class,()->s.openRegency(HOST,REGION,ELECTORS,THREE));
        assertThrows(IllegalStateException.class,()->s.open(motion,HOST,REGION,ELECTORS));
        s.closeMeeting();s.openMeeting();
        Ballot next=s.openRegency(HOST,REGION,ELECTORS,THREE);
        assertEquals(Set.of(HA,HB,HC,"abstain"),options(next));
    }
    @Test void closeRecoveryRecordsTieBeforeCoreClose() throws Exception {
        var f=fixture(ALLOW);var s=f.service();
        Ballot b=s.openRegency(HOST,REGION,ELECTORS,THREE);f.ledger().fail=true;
        assertThrows(IOException.class,()->s.close(b.definition().id(),HOST));
        var result=s.state().pending().result();
        assertEquals(new SuccessionRules.Result(SuccessionRules.Decision.TIED,"",List.of(HA,HB,HC)),result);
        assertEquals(BallotStatus.OPEN,f.ledger().saved.ballots().get(b.definition().id()).status());
        f.ledger().fail=false;var restarted=service(f.repo(),f.ledger(),ALLOW);restarted.recover();
        assertNull(restarted.state().pending());assertEquals(result,restarted.state().succession().rounds().get(b.definition().id()).result());
        assertEquals(THREE.keySet(),restarted.state().succession().remaining());
        restarted.recover();assertEquals(THREE.keySet(),restarted.state().succession().remaining());
    }
    @Test void closeRecoveryAfterCoreCommitRetainsResult() throws Exception {
        var f=fixture(ALLOW);var s=f.service();Ballot b=s.openRegency(HOST,REGION,ELECTORS,THREE);
        s.cast(b.definition().id(), A, HA);s.cast(b.definition().id(), B, HB);
        f.repo().failAt=f.repo().saves+2;
        assertThrows(IOException.class,()->s.close(b.definition().id(),HOST));
        var result=s.state().pending().result();assertEquals(HC,result.house());
        assertEquals(BallotStatus.CLOSED,f.ledger().saved.ballots().get(b.definition().id()).status());
        var restarted=service(f.repo(),f.ledger(),ALLOW);restarted.recover();
        assertEquals(result,restarted.state().succession().rounds().get(b.definition().id()).result());
        assertEquals(Set.of(HA,HB),restarted.state().succession().remaining());
    }
    @Test void tiedFinalLeavesThroneVacant() throws Exception {
        var s=fixture(ALLOW).service();
        Ballot finalBallot=s.openRegency(HOST,REGION,ELECTORS,Map.of(HA,"A",HB,"B"));
        s.cast(finalBallot.definition().id(), A, HA);
        s.cast(finalBallot.definition().id(), B, HB);
        s.close(finalBallot.definition().id(), HOST);
        assertEquals(SuccessionState.Stage.VACANT,s.state().succession().stage());
        assertEquals(List.of("rejected","vacant"),s.politicalEvidence(finalBallot.definition().id()).stream().map(fact->fact.activity()).toList());
    }

    @Test void restartStillAcceptsPreviouslyRecordedTieBreak() throws Exception {
        var f=fixture(ALLOW);var s=f.service();
        Ballot b=s.openRegency(HOST,REGION,ELECTORS,THREE);
        f.ledger().fail=true;
        UUID ballot=b.definition().id();
        assertThrows(IOException.class,()->s.close(ballot,HOST));
        var oldResult=new SuccessionRules.Result(SuccessionRules.Decision.ELIMINATED,HB,List.of(HA,HB,HC));
        var state=s.state();
        var oldPending=new ProceedingsState.Pending(ProceedingsState.Operation.CLOSE,ballot,HOST,"",oldResult);
        f.repo().saved=new ProceedingsState(state.revision(),state.meeting(),state.phase(),state.votingRegion(),
                state.lecterns(),state.motions(),state.attempts(),state.activeBallot(),oldPending,state.calls(),
                state.succession(),state.deferredAt());
        f.ledger().fail=false;
        var restarted=service(f.repo(),f.ledger(),ALLOW);
        restarted.recover();
        assertEquals(Set.of(HA,HC),restarted.state().succession().remaining());
        assertEquals(oldResult,restarted.state().succession().rounds().get(ballot).result());
        assertEquals(restarted.state(),service(f.repo(),f.ledger(),ALLOW).state());
    }
    @Test void withdrawalConfirmationAndUnresolvedHaveNoInventedWinner() throws Exception {
        var f=fixture(ALLOW);var s=f.service();Ballot b=s.openRegency(HOST,REGION,ELECTORS,THREE);
        s.cast(b.definition().id(), A, HB);s.cast(b.definition().id(), B, HC);
        s.close(b.definition().id(),HOST);s.withdrawCandidate(HB,HOST,"Withdrawn");s.closeMeeting();s.openMeeting();
        Ballot confirmation=s.openRegency(HOST,REGION,ELECTORS,THREE);
        assertEquals(Set.of("yes","no","abstain"),options(confirmation));
        s.cast(confirmation.definition().id(),A,"yes");s.cast(confirmation.definition().id(),B,"yes");s.close(confirmation.definition().id(),HOST);
        assertEquals(SuccessionState.Stage.CROWNED,s.state().succession().stage());assertEquals(HC,s.state().succession().crowned());
        var other=fixture(ALLOW);Ballot open=other.service().openRegency(HOST,REGION,ELECTORS,THREE);
        other.service().close(open.definition().id(),HOST);other.service().endSuccessionUnresolved();
        assertEquals(SuccessionState.Stage.UNRESOLVED,other.service().state().succession().stage());assertEquals("",other.service().state().succession().crowned());
    }
    @Test void gateDenialWritesNothingAndRecoveryDoesNotRepeatGate() throws Exception {
        class Gate implements ProceedingsService.ProgressionGate {
            boolean deny;int regency,meeting;
            public void beforeRegency(int m) { regency++;if(deny)throw new IllegalStateException("due"); }
            public void beforeMeetingClose(int m) { meeting++;if(deny)throw new IllegalStateException("due"); }
        }
        Gate gate=new Gate();var f=fixture(gate);var s=f.service();gate.deny=true;
        int saves=f.repo().saves;var before=s.state();
        assertThrows(IllegalStateException.class,()->s.openRegency(HOST,REGION,ELECTORS,THREE));
        assertThrows(IllegalStateException.class,s::closeMeeting);assertEquals(saves,f.repo().saves);assertEquals(before,s.state());
        gate.deny=false;f.ledger().fail=true;assertThrows(IOException.class,()->s.openRegency(HOST,REGION,ELECTORS,THREE));
        int calls=gate.regency;gate.deny=true;f.ledger().fail=false;
        var restarted=service(f.repo(),f.ledger(),gate);restarted.recover();assertEquals(calls,gate.regency);
    }
    @Test void legacyMigrationAndCurrentRestartPreserveHistory(@TempDir Path root) throws Exception {
        Path journal=root.resolve("proceedings.json"),ledger=root.resolve("ballots.json");
        var ballotService=new BallotService(new BallotStore(ledger),Clock.systemUTC());
        var s=new ProceedingsService(new ProceedingsStore(journal),ballotService,Clock.systemUTC());
        s.region(REGION.id());s.openMeeting();UUID id=UUID.randomUUID();s.propose(motion(id,HOST,"",true));
        Ballot b=s.open(id,HOST,REGION,ELECTORS);s.cast(b.definition().id(),A,"yes");
        // Produce a genuine schema-1-shaped pending operation with existing history.
        var tree=JsonParser.parseString(Files.readString(journal)).getAsJsonObject();
        tree.addProperty("schemaVersion",1);var state=tree.getAsJsonObject("state");state.remove("succession");state.remove("deferredAt");state.getAsJsonObject("motions").asMap().values().forEach(m->{m.getAsJsonObject().remove("foreign");m.getAsJsonObject().remove("reinstatement");});
        var pending=new com.google.gson.JsonObject();pending.addProperty("operation","CLOSE");pending.addProperty("ballot",b.definition().id().toString());pending.addProperty("actor",HOST.toString());pending.addProperty("reason","");state.add("pending",pending);
        Files.writeString(journal,tree.toString());
        var migrated=new ProceedingsService(new ProceedingsStore(journal),new BallotService(new BallotStore(ledger),Clock.systemUTC()),Clock.systemUTC());
        assertEquals(SuccessionState.empty(),migrated.state().succession());assertEquals(1,migrated.state().motions().size());
        assertNull(migrated.state().pending().result());migrated.recover();
        assertEquals(6,JsonParser.parseString(Files.readString(journal)).getAsJsonObject().get("schemaVersion").getAsInt());
        var reloaded=new ProceedingsService(new ProceedingsStore(journal),new BallotService(new BallotStore(ledger),Clock.systemUTC()),Clock.systemUTC());
        assertEquals(migrated.state(),reloaded.state());assertEquals(1,reloaded.state().attempts().size());
        assertEquals("yes",reloaded.view(b.definition().id(),A).ownChoice());
    }
    @Test void currentJournalRoundTripAndTamperedPendingResultFailsClosed(@TempDir Path root) throws Exception {
        Path journal=root.resolve("proceedings.json"),ledger=root.resolve("ballots.json");
        var repo=new ProceedingsStore(journal);var core=new BallotStore(ledger);
        var s=new ProceedingsService(repo,new BallotService(core,Clock.systemUTC()),Clock.systemUTC(),ALLOW);
        s.region(REGION.id());s.openMeeting();Ballot b=s.openRegency(HOST,REGION,ELECTORS,THREE);
        var reloaded=new ProceedingsService(new ProceedingsStore(journal),new BallotService(new BallotStore(ledger),Clock.systemUTC()),Clock.systemUTC(),ALLOW);
        assertEquals(s.state(),reloaded.state());
        var tree=JsonParser.parseString(Files.readString(journal)).getAsJsonObject();
        var pending=new com.google.gson.JsonObject();pending.addProperty("operation","CLOSE");pending.addProperty("ballot",b.definition().id().toString());pending.addProperty("actor",HOST.toString());pending.addProperty("reason","");
        var result=new com.google.gson.JsonObject();result.addProperty("decision","CROWNED");result.addProperty("house",HA);result.add("tiedLast",new com.google.gson.JsonArray());pending.add("result",result);tree.getAsJsonObject("state").add("pending",pending);
        Files.writeString(journal,tree.toString());String tampered=Files.readString(journal);
        var corrupt=new ProceedingsService(new ProceedingsStore(journal),new BallotService(new BallotStore(ledger),Clock.systemUTC()),Clock.systemUTC(),ALLOW);
        assertThrows(IllegalStateException.class,corrupt::recover);assertEquals(tampered,Files.readString(journal));
        assertEquals(BallotStatus.OPEN,new BallotStore(ledger).load().ballots().get(b.definition().id()).status());
    }
    @Test void enclosingMeetingCannotPrecedeSuccessionHistory() throws Exception {
        var f=fixture(ALLOW);var s=f.service();
        var first=s.openRegency(HOST,REGION,ELECTORS,THREE);s.voidBallot(first.definition().id(),HOST,"Technical mistake");
        s.closeMeeting();s.openMeeting();s.withdrawCandidate(HA,HOST,"Withdrawn at the next meeting");
        var state=s.state();
        assertThrows(IllegalArgumentException.class,()->new ProceedingsState(state.revision(),1,state.phase(),state.votingRegion(),state.lecterns(),state.motions(),state.attempts(),state.activeBallot(),state.pending(),state.calls(),state.succession()));
    }

}
