package io.github.chronicle.lastcouncil.server;

import io.github.chronicle.core.profile.CharacterProfile;
import io.github.chronicle.core.server.*;
import io.github.chronicle.lastcouncil.content.*;
import io.github.chronicle.lastcouncil.content.HousePreparation.Draft;
import io.github.chronicle.lastcouncil.house.HouseRoster;
import io.github.chronicle.lastcouncil.network.PreparationPayloads;
import io.github.chronicle.lastcouncil.network.PreparationPayloads.*;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import java.io.IOException;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.*;

import static net.minecraft.server.command.CommandManager.literal;

final class PreparationRuntime {
    private static final long SLATE_SALT=0x9E3779B97F4A7C15L;
    private static final SecureRandom SEEDS=new SecureRandom();
    private static final Map<MinecraftServer,State> WORLDS=new IdentityHashMap<>();
    private static final java.util.regex.Pattern VARIABLE=java.util.regex.Pattern.compile("\\$\\{([^}]+)}");

    private PreparationRuntime() { }

    static void register() {
        PreparationPayloads.register();
        CampaignRuntimeLifecycle.onClose(WORLDS::remove);
        CampaignRuntimeLifecycle.beforeFirstStart(PreparationRuntime::checkFirstStart);
        ServerPlayNetworking.registerGlobalReceiver(Request.ID,(q,c)->c.server().execute(()->player(c.player(),q)));
        ServerPlayNetworking.registerGlobalReceiver(HostRequest.ID,(q,c)->c.server().execute(()->host(c.player(),q)));
        CommandRegistrationCallback.EVENT.register((dispatcher,registry,environment)->dispatcher.register(
                literal("chronicle").then(literal("council").then(literal("preparation")
                        .requires(source->source.getPlayer()!=null&&CouncilRuntime.isChancellor(source.getServer(),source.getPlayer().getUuid()))
                        .executes(context->{host(context.getSource().getPlayerOrThrow(),new HostRequest(new UUID(0,0),HostAction.OPEN,-1));return 1;})))));
    }

    static void load(MinecraftServer server,Path root,CouncilContent content) throws IOException {
        var store=new HousePreparationStore(root);
        var state=new State(store,store.load());
        if(state.value!=null)state.catalogue(content);
        WORLDS.put(server,state);
    }

    static boolean enabled(CouncilContent content) {
        return content.drawRules().secretDrawMode()==CouncilContent.SecretDrawMode.PLAYER_CHOICE;
    }

    static HouseRoster candidateRoster(MinecraftServer server,HouseRoster roster,boolean committed) {
        var state=WORLDS.get(server);
        if(state==null||!enabled(CouncilRuntime.content(server)))return roster;
        if(committed&&(state.value==null||state.value.candidates().isEmpty()))return roster;
        Set<UUID> slate=state.value!=null&&(committed||state.source==CouncilRuntime.content(server)
                &&state.value.pinned(roster,CouncilRuntime.officeRevision(server),state.catalogue))?state.value.candidates():Set.of();
        return HousePreparation.candidateRoster(roster,slate);
    }

    static Set<String> initialCandidates(MinecraftServer server) {
        var state=WORLDS.get(server);
        if(state==null||state.value==null||!enabled(CouncilRuntime.content(server)))return Set.of();
        var ids=new TreeSet<String>();
        CouncilRuntime.rawRoster(server).assignments().forEach((owner,assignment)->{
            if(state.value.candidates().contains(owner)&&!RebellionRuntime.rebel(server,assignment.houseId()))ids.add(assignment.houseId());
        });
        return ids;
    }

    static HouseCast issue(MinecraftServer server,HouseCastIssuer issuer,CouncilContent content,HouseRoster base) throws IOException {
        var state=WORLDS.get(server);
        if(!enabled(content)||state==null||state.value==null||state.value.candidates().isEmpty())
            return issuer.ensure(content,base,SEEDS::nextLong,CouncilRuntime.participating(server));
        state.store.verifyUnchanged();
        var saved=state.value;
        if(!saved.pinned(base,CouncilRuntime.officeRevision(server),state.catalogue(content)))
            throw new IllegalStateException("Prepared papers no longer match their saved roster.");
        var selected=HousePreparation.candidateRoster(base,saved.candidates());
        return issuer.ensurePlanned(content,base,()->HouseCastGenerator.generateChosen(content,selected,saved.seed(),saved.drafts()));
    }

    private static boolean setupOpen(MinecraftServer server) {
        return ChronicleRuntime.service(server).state().sessionNumber()==0&&!CouncilRuntime.papersCommitted(server);
    }

    private static State current(MinecraftServer server,HouseRoster roster,CouncilContent content) throws IOException {
        if(!enabled(content)||!setupOpen(server))throw new IllegalStateException("Paper preparation is closed for this campaign.");
        var state=WORLDS.get(server);
        if(state==null)throw new IllegalStateException("Paper preparation is unavailable.");
        state.store.verifyUnchanged();
        var key=state.catalogue(content);
        long office=CouncilRuntime.officeRevision(server);
        var next=state.value==null?new HousePreparation(0,SEEDS.nextLong(),roster.revision(),office,key,Map.of(),Set.of())
                :state.value.rebase(roster,office,key);
        if(next!=state.value) state.save(next);
        return state;
    }

    private static void player(ServerPlayerEntity player,Request request) {
        try {
            var server=player.getEntityWorld().getServer();
            if(!CouncilRuntime.acceptPreparationRequest(player))return;
            var content=CouncilRuntime.content(server);
            var base=CouncilRuntime.rawRoster(server);
            var owner=player.getUuid();
            var assignment=base.assignments().get(owner);
            if(assignment==null)throw new IllegalStateException("Ask the Chancellor to assign your House first.");
            var state=current(server,base,content);
            var prepared=state.value;
            var slate=prepared.candidates();
            var roster=HousePreparation.candidateRoster(base,slate.isEmpty()?base.assignments().keySet():slate);
            var offered=state.shortlists(content,base).get(owner);
            String message="";
            if(request.save()!=null) {
                var draft=request.save();
                var previous=prepared.drafts().get(owner);
                if(!request.catalogue().equals(prepared.catalogue())||!Objects.equals(request.expected(),previous))
                    throw new IllegalStateException("Your saved choices or catalogue changed. Refresh and try again.");
                if(!slate.isEmpty()&&(previous==null||!previous.houseSecret().equals(draft.houseSecret())
                        ||!previous.generalSecret().equals(draft.generalSecret())||previous.volunteer()!=draft.volunteer()))
                    throw new IllegalStateException("The slate is set. Only goals can change now.");
                var eligibleGoals=validate(content,roster,owner,draft,offered);
                if(!slate.isEmpty()&&previous.goals().stream().anyMatch(id->eligibleGoals.contains(id)&&!draft.goals().contains(id)))
                    throw new IllegalStateException("Only goals made unavailable by the candidate slate can be replaced.");
                state.save(prepared.withDraft(owner,draft));
                prepared=state.value;
                message="Your choices are saved.";
            }
            var saved=prepared.drafts().get(owner);
            List<String> invalid=new ArrayList<>();
            var compatibleGoals=HousePreparation.goals(content,roster,owner,List.of());
            if(saved!=null) {
                try {
                    var pair=HousePreparation.selectedSecrets(content,roster,owner,saved);
                    compatibleGoals=HousePreparation.goals(content,roster,owner,pair);
                } catch(IllegalArgumentException ignored) {
                    message="Review your saved secrets after the House setup changed.";
                }
                Set<String> valid=new HashSet<>();
                for(var goal:compatibleGoals)valid.add(goal.id());
                for(String id:saved.goals())if(!valid.contains(id))invalid.add(id);
            }
            var title=content.houses().get(assignment.houseId()).title();
            if(request.pool()==Pool.GOALS&&!request.houseSecret().isBlank()
                    &&offered.stream().anyMatch(secret->secret.id().equals(request.generalSecret()))){
                try {
                    var selection=new Draft(assignment.houseId(),request.houseSecret(),request.generalSecret(),List.of(),false);
                    compatibleGoals=HousePreparation.goals(content,roster,owner,
                            HousePreparation.selectedSecrets(content,roster,owner,selection));
                } catch(IllegalArgumentException ignored) {
                    // A draft pair can be incomplete while the player browses.
                }
            }
            var options=switch(request.pool()) {
                case HOUSE -> HousePreparation.houseSecrets(content,roster,owner).stream().map(s->option(s,title)).toList();
                case GENERAL -> offered.stream().map(s->option(s,title)).toList();
                case GOALS -> compatibleGoals.stream().map(g->new Option(g.id(),preview(g.text(),title),false)).toList();
                case CROWN -> List.<Option>of();
            };
            int pages=Math.max(1,(options.size()+7)/8),page=Math.min(pages-1,request.page());
            ServerPlayNetworking.send(player,new View(request.request(),request.pool(),page,pages,prepared.catalogue(),
                    assignment.houseId(),title,content.goalsPerHouse(),saved,
                    options.subList(page*8,Math.min(options.size(),page*8+8)),invalid,!slate.isEmpty(),slate.contains(owner),message));
        } catch(IOException|RuntimeException failure) {CouncilRuntime.preparationNotice(player,request.request(),failure);}
    }

    private static Option option(CouncilContent.SecretTemplate secret,String title) {
        var substitutions=new HashMap<>(secret.facts());
        for(var number:secret.numbers().entrySet()) {
            var range=number.getValue();
            substitutions.put("number."+number.getKey(),range.min()==range.max()?Integer.toString(range.min()):range.min()+"–"+range.max());
        }
        return new Option(secret.id(),preview(secret.text(),title,substitutions),secret.positive());
    }

    private static String preview(String text,String title) {
        return preview(text,title,Map.of());
    }

    private static String preview(String text,String title,Map<String,String> substitutions) {
        var matcher=VARIABLE.matcher(text);
        var out=new StringBuilder();
        int from=0;
        while(out.length()<CouncilContent.MAX_TEXT&&matcher.find()){
            appendPreview(out,text.substring(from,matcher.start()));
            String value=switch(matcher.group(1)){
                case "house.own","house.title"->title;
                case "house.other","other.title"->"another House";
                default->substitutions.getOrDefault(matcher.group(1),matcher.group());
            };
            appendPreview(out,value);
            from=matcher.end();
        }
        appendPreview(out,text.substring(from));
        return out.toString();
    }

    private static void appendPreview(StringBuilder out,String text) {
        int end=Math.min(text.length(),CouncilContent.MAX_TEXT-out.length());
        if(end>0&&Character.isHighSurrogate(text.charAt(end-1)))end--;
        out.append(text,0,end);
    }

    private static Set<String> validate(CouncilContent content,HouseRoster roster,UUID owner,Draft draft,
                                        List<CouncilContent.SecretTemplate> offered) {
        if(offered.stream().noneMatch(entry->entry.id().equals(draft.generalSecret())))
            throw new IllegalArgumentException("Choose a general secret from your current shortlist.");
        var pair=HousePreparation.selectedSecrets(content,roster,owner,draft);
        var goals=HousePreparation.goals(content,roster,owner,pair);
        Set<String> valid=new HashSet<>();
        for(var goal:goals)valid.add(goal.id());
        if(draft.goals().size()!=content.goalsPerHouse()||!valid.containsAll(draft.goals()))
            throw new IllegalArgumentException("Choose the required number of eligible goals.");
        return valid;
    }

    private static void host(ServerPlayerEntity player,HostRequest request) {
        var server=player.getEntityWorld().getServer();
        try {
            if(!CouncilRuntime.acceptPreparationRequest(player))return;
            if(!CouncilRuntime.isChancellor(server,player.getUuid()))throw new IllegalStateException("Only the assigned Chancellor can manage readiness.");
            var content=CouncilRuntime.content(server);
            var base=CouncilRuntime.rawRoster(server);
            var state=current(server,base,content);
            var board=board(server,content,base,state);
            if(request.action()!=HostAction.OPEN&&request.revision()!=state.value.revision())
                throw new IllegalStateException("Paper readiness changed. Refresh before confirming.");
            String message="";
            switch(request.action()) {
                case OPEN -> { }
                case SET_SLATE -> {
                    if(!state.value.candidates().isEmpty())throw new IllegalStateException("The candidate slate is already set.");
                    if(!board.problem().isEmpty())throw new IllegalStateException(board.problem());
                    var slate=HousePreparation.drawCandidates(base.assignments().keySet(),board.volunteers(),state.value.seed()^SLATE_SALT);
                    state.save(state.value.withCandidates(slate));
                    String announced=String.join(", ",slate.stream().map(owner->content.houses().get(base.assignments().get(owner).houseId()).title()).sorted().toList());
                    for(var online:server.getPlayerManager().getPlayerList())
                        online.sendMessage(Text.literal("Crown candidates: "+announced+"."),false);
                    board=board(server,content,base,state);
                    message="Candidate slate set.";
                }
                case START -> {
                    requireReady(state,board);
                    if(!ChronicleCommands.startPreparedCampaign(player.getCommandSource()))
                        throw new IllegalStateException("Play did not start. Check the message in chat.");
                    message="Session started. House papers are being issued.";
                    board=new Readiness(board.rows(),board.volunteers(),board.online(),"The first session is active.");
                }
            }
            int players=base.assignments().size();
            ServerPlayNetworking.send(player,new HostView(request.request(),state.value.revision(),board.rows(),board.online(),
                    board.volunteers().size(),HousePreparation.slots(players),!state.value.candidates().isEmpty(),
                    state.value.candidates().isEmpty()&&board.problem().isEmpty(),!state.value.candidates().isEmpty()&&board.problem().isEmpty(),board.problem(),message));
        } catch(IOException|RuntimeException failure){
            if(request.request().equals(io.github.chronicle.lastcouncil.network.CouncilPayloads.NONE))
                player.sendMessage(Text.literal(CouncilRuntime.preparationError(failure)),false);
            else CouncilRuntime.preparationNotice(player,request.request(),failure);
        }
    }

    private static void checkFirstStart(MinecraftServer server) throws IOException {
        if(!CouncilRuntime.active())return;
        var content=CouncilRuntime.content(server);
        if(!enabled(content)||CouncilRuntime.papersCommitted(server))return;
        var base=CouncilRuntime.rawRoster(server);
        var state=current(server,base,content);
        requireReady(state,board(server,content,base,state));
        // Validate the deterministic papers before Core changes phase. Issuance saves the same result.
        HouseCastGenerator.generateChosen(content,HousePreparation.candidateRoster(base,state.value.candidates()),
                state.value.seed(),state.value.drafts());
    }

    private static void requireReady(State state,Readiness readiness) {
        if(!readiness.problem().isEmpty())throw new IllegalStateException(readiness.problem());
        if(state.value.candidates().isEmpty())throw new IllegalStateException("Set the candidate slate in House & papers first.");
    }

    private record Readiness(List<ReadyHouse> rows,Set<UUID> volunteers,int online,String problem) { }

    private static Readiness board(MinecraftServer server,CouncilContent content,HouseRoster base,State state) throws IOException {
        var prepared=state.value;
        var roster=HousePreparation.candidateRoster(base,prepared.candidates().isEmpty()?base.assignments().keySet():prepared.candidates());
        var online=CouncilRuntime.participating(server);
        var shortlists=state.shortlists(content,base);
        var rows=new ArrayList<ReadyHouse>();
        var volunteers=new HashSet<UUID>();
        int checkedIn=0;
        boolean needChoices=false;
        for(var assignment:base.assignments().values()) {
            var owner=assignment.owner();
            var player=server.getPlayerManager().getPlayer(owner);
            var name=content.houses().get(assignment.houseId()).title();
            CharacterProfile card=Profiles.publicCard(server,owner,player==null?"Assigned character":player.getName().getString());
            var draft=prepared.drafts().get(owner);
            String status;
            if(!assignment.councilMember()) status="No Council seat";
            else if(!online.contains(owner)) status="Not checked in";
            else {
                checkedIn++;
                if(draft==null)status="Choosing papers";
                else {
                    try {
                        validate(content,roster,owner,draft,shortlists.get(owner));
                        status="Ready";
                        if(draft.volunteer())volunteers.add(owner);
                    } catch(IllegalArgumentException invalid) {status="Review choices";}
                }
                if(!status.equals("Ready"))needChoices=true;
            }
            rows.add(new ReadyHouse(name,card.name(),status,prepared.candidates().contains(owner)));
        }
        rows.sort(Comparator.comparing(ReadyHouse::name));
        UUID office=CouncilRuntime.chancellorId(server);
        var chancellor=office==null?null:server.getPlayerManager().getPlayer(office);
        String problem="";
        if(chancellor==null||chancellor.isSpectator())problem="The assigned Chancellor must be online.";
        else if(base.assignments().size()<6)problem="Assign at least six Houses plus the Chancellor.";
        else if(checkedIn!=base.assignments().size())problem="All assigned Houses must be online and have joined play.";
        else if(needChoices)problem="Wait for every representative to save eligible choices.";
        return new Readiness(rows,volunteers,checkedIn,problem);
    }

    private static final class State {
        final HousePreparationStore store;
        HousePreparation value;
        CouncilContent source;
        String catalogue;
        HouseRoster offersRoster;
        Map<UUID,List<CouncilContent.SecretTemplate>> offers=Map.of();

        State(HousePreparationStore store,HousePreparation value){this.store=store;this.value=value;}

        void save(HousePreparation next) throws IOException {store.save(next);value=next;}

        String catalogue(CouncilContent content) throws IOException {
            if(source!=content) {
                try {
                    var digest=MessageDigest.getInstance("SHA-256").digest(CouncilContentJson.encode(content));
                    catalogue=HexFormat.of().formatHex(digest);
                } catch(NoSuchAlgorithmException exception){throw new IOException("Unable to fingerprint House content.",exception);}
                source=content;
                offersRoster=null;
            }
            return catalogue;
        }

        Map<UUID,List<CouncilContent.SecretTemplate>> shortlists(CouncilContent content,HouseRoster roster) {
            if(!roster.equals(offersRoster)) {
                offers=value.shortlists(content,roster);
                offersRoster=roster;
            }
            return offers;
        }
    }
}
