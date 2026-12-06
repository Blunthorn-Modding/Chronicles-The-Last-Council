package io.github.chronicle.lastcouncil.client;

import io.github.chronicle.lastcouncil.content.HousePreparation.Draft;
import io.github.chronicle.lastcouncil.network.CouncilPayloads.Notice;
import io.github.chronicle.lastcouncil.network.PreparationPayloads.*;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.ConfirmScreen;
import net.minecraft.text.Text;
import java.util.*;

final class PreparationScreen extends CouncilScreen {
    private View view;
    private Pool pool=Pool.HOUSE;
    private UUID pending;
    private int age;
    private boolean saving;
    private String houseSecret="", generalSecret="", selected="";
    private Boolean volunteer;
    private final Set<String> goals=new LinkedHashSet<>();
    private final Map<String,Boolean> polarity=new HashMap<>();

    PreparationScreen(Screen parent) {super("Prepare House papers",parent);}

    private void send(Pool target,int page,Draft draft) {
        if(pending!=null||!ClientPlayNetworking.canSend(Request.ID))return;
        pending=UUID.randomUUID();
        age=0;
        saving=draft!=null;
        ClientPlayNetworking.send(new Request(pending,target,page,view==null?"":view.catalogue(),
                view==null?null:view.saved(),draft,houseSecret,generalSecret));
    }

    void accept(View next) {
        if(!next.request().equals(pending))return;
        boolean reload=view==null||saving||!view.house().equals(next.house())||!view.catalogue().equals(next.catalogue())
                ||!Objects.equals(view.saved(),next.saved())||(!view.slateSet()&&next.slateSet());
        pending=null;
        saving=false;
        if(reload) {
            var saved=next.saved();
            houseSecret=saved==null?"":saved.houseSecret();
            generalSecret=saved==null?"":saved.generalSecret();
            goals.clear();
            if(saved!=null)goals.addAll(saved.goals());
            volunteer=saved==null?null:saved.volunteer();
            if(view==null||!view.catalogue().equals(next.catalogue())||!view.house().equals(next.house()))polarity.clear();
        }
        if(next.pool()==Pool.HOUSE||next.pool()==Pool.GENERAL)
            for(var option:next.options())polarity.put(option.id(),option.positive());
        if(view==null||pool!=next.pool()||view.page()!=next.page())selected="";
        view=next;
        pool=next.pool();
        message(next.message());
        rebuildPreservingFocus();
    }

    boolean notice(Notice notice) {
        if(!notice.request().equals(pending))return false;
        pending=null;
        saving=false;
        message(notice.message());
        rebuildPreservingFocus();
        return true;
    }

    @Override public void tick() {
        if(pending!=null&&++age>200){pending=null;saving=false;message("No answer from the server. Refresh to check your saved choices.");rebuildPreservingFocus();}
    }

    @Override protected void init() {
        frame(500,340);
        int x=left+12,w=panelWidth-24,y=top+35;
        if(view==null){
            body(pending==null&&!feedback.isBlank()?feedback:"Reading your House choices…",x,y,w,42);
            button("Refresh",x,y+50,w,()->{feedback="";send(pool,0,null);});
            if(pending==null&&feedback.isBlank())send(pool,0,null);
            return;
        }
        int tabs=(w-9)/4;
        String[] names=panelWidth<370?new String[]{"House","General","Goals","Crown"}
                :new String[]{"House secret","General secret","Goals","Crown"};
        for(Pool tab:Pool.values())button(names[tab.ordinal()],x+tab.ordinal()*(tabs+3),y,tabs,
                ()->send(tab,0,null)).active=tab!=pool&&pending==null;
        y+=25;
        int footer=top+panelHeight-39;
        if(pool==Pool.CROWN) crown(x,y,w,footer);
        else options(x,y,w,footer);
        int part=(w-4)/2;
        boolean complete=!houseSecret.isBlank()&&!generalSecret.isBlank()&&volunteer!=null&&goals.size()==view.goalCount();
        button("Save choices",x,footer,part,()->send(pool,view.page(),
                new Draft(view.house(),houseSecret,generalSecret,List.copyOf(goals),volunteer))).active=complete&&pending==null;
        button("Refresh",x+part+4,footer,part,()->send(pool,view.page(),null)).active=pending==null;
    }

    private void crown(int x,int y,int w,int footer) {
        if(view.slateSet()){
            body(view.candidate()?"You are a crown candidate.":"You are a Council representative.",x,y,w,38);
            return;
        }
        button(Boolean.TRUE.equals(volunteer)?"> Volunteer for the Crown":"Volunteer for the Crown",x,y,w,()->{volunteer=true;clearAndInit();});
        button(Boolean.FALSE.equals(volunteer)?"> Prefer not to run":"Prefer not to run",x,y+23,w,()->{volunteer=false;clearAndInit();});
        body("Volunteers are considered first. If places remain, the draw can select other Houses.",x,y+50,w,Math.max(20,footer-y-56));
    }

    private void options(int x,int y,int w,int footer) {
        var entries=view.options();
        if(entries.isEmpty()){
            body(pool==Pool.GOALS?"No eligible goals on this page.":"No eligible secrets on this page.",x,y,w,32);
            return;
        }
        int leftWidth=Math.max(85,w*43/100),dx=x+leftWidth+6,dw=w-leftWidth-6;
        int controls=footer-24;
        var current=entries.stream().filter(o->o.id().equals(selected)).findFirst().orElse(entries.getFirst());
        selected=current.id();
        rows("options-"+pool+"-"+view.page(),entries.stream().map(o->new Choice(o.id(),
                (chosen(o.id())?"✓ ":"")+label(o.text()))).toList(),selected,x,y,leftWidth,
                Math.max(22,controls-y-3),id->{selected=id;rebuildPreservingFocus();});
        String heading=pool==Pool.GOALS?"Goals · "+goals.size()+"/"+view.goalCount():current.positive()?"Positive secret":"Negative secret";
        if(pool==Pool.GOALS&&!view.invalidGoals().isEmpty())heading+=" · review saved goals";
        boolean chosen=chosen(current.id());
        boolean lockedGoal=view.slateSet()&&view.saved()!=null&&view.saved().goals().contains(current.id())
                &&!view.invalidGoals().contains(current.id());
        boolean conflict=pool!=Pool.GOALS&&current.positive()
                &&Boolean.TRUE.equals(polarity.get(pool==Pool.HOUSE?generalSecret:houseSecret));
        if(pool==Pool.GOALS) button(chosen?(lockedGoal?"Saved goal":"Remove goal"):"Choose goal",dx,controls,dw,()->{
            if(chosen)goals.remove(current.id());else goals.add(current.id());
            rebuildPreservingFocus();
        }).active=chosen?!lockedGoal:goals.size()<view.goalCount();
        else button(chosen?"Selected":conflict?"Choose a negative secret":"Choose secret",dx,controls,dw,()->{
            if(pool==Pool.HOUSE)houseSecret=current.id();else generalSecret=current.id();
            rebuildPreservingFocus();
        }).active=!chosen&&!view.slateSet()&&!conflict;
        if(pool==Pool.GOALS&&!view.invalidGoals().isEmpty()&&goals.stream().anyMatch(view.invalidGoals()::contains)){
            button("Clear unavailable",dx,y,dw,()->{goals.removeAll(view.invalidGoals());rebuildPreservingFocus();});
            y+=24;
        }
        String details=current.text()+(pool==Pool.GOALS?"":"\n\nChoose at most one positive secret.");
        sections("detail-"+selected,List.of(new SectionCard(heading,details)),dx,y,dw,Math.max(14,controls-y-3));
        if(view.pages()>1){
            int half=(leftWidth-4)/2;
            button("Prev",x,controls,half,()->send(pool,view.page()-1,null)).active=view.page()>0&&pending==null;
            button("Next",x+half+4,controls,half,()->send(pool,view.page()+1,null)).active=view.page()+1<view.pages()&&pending==null;
        }
    }

    private String label(String text) {
        String line=text.strip().replace('\n',' ');
        for(String prefix:List.of("Your House wants ","Your family ","Your House ",view.title()+" ",
                view.title().replaceFirst("^House ","")+" ")) {
            if(line.startsWith(prefix)&&line.length()>prefix.length()) {
                String shorter=line.substring(prefix.length());
                return Character.toUpperCase(shorter.charAt(0))+shorter.substring(1);
            }
        }
        return line;
    }

    private boolean chosen(String id) {return switch(pool){case HOUSE->id.equals(houseSecret);case GENERAL->id.equals(generalSecret);case GOALS->goals.contains(id);default->false;};}

    static final class Readiness extends CouncilScreen {
        private HostView view;
        private UUID pending;
        private int age;

        Readiness(Screen parent) {super("House readiness",parent);}
        Readiness(HostView view){this((Screen)null);this.view=view;}

        void accept(HostView next){
            if(!next.request().equals(pending))return;
            view=next;pending=null;message(next.message());rebuildPreservingFocus();
        }

        boolean notice(Notice notice) {
            if(!notice.request().equals(pending))return false;
            pending=null;message(notice.message());rebuildPreservingFocus();return true;
        }

        private void send(HostAction action){
            if(pending!=null||!ClientPlayNetworking.canSend(HostRequest.ID))return;
            pending=UUID.randomUUID();age=0;
            ClientPlayNetworking.send(new HostRequest(pending,action,view==null?-1:view.revision()));
        }

        @Override public void tick(){
            if(pending!=null&&++age>200){pending=null;message("Refresh to check the latest readiness.");rebuildPreservingFocus();}
        }

        @Override protected void init(){
            frame(500,340);
            int x=left+12,w=panelWidth-24,y=top+36,footer=top+panelHeight-40;
            if(view==null){
                body(feedback.isBlank()?"Reading House readiness…":feedback,x,y,w,42);
                button("Refresh",x,footer,w,()->send(HostAction.OPEN));
                if(pending==null&&feedback.isBlank())send(HostAction.OPEN);
                return;
            }
            String counts=view.players()+" Houses checked in  ·  "+view.seats()+" crown places  ·  "+view.volunteers()+" volunteers";
            body(counts+(view.problem().isBlank()?"":"\n"+view.problem()),x,y,w,39);
            y+=42;
            sections("readiness",view.houses().stream().map(house->new SectionCard(house.name(),
                    house.representative()+" · "+house.status()+(house.candidate()?" · Crown candidate":""))).toList(),
                    x,y,w,Math.max(16,footer-y-4));
            int half=(w-4)/2;
            button("Refresh",x,footer,half,()->send(HostAction.OPEN)).active=pending==null;
            HostAction action=view.slateSet()?HostAction.START:HostAction.SET_SLATE;
            String label=view.slateSet()?"Start first session":"Set candidate slate";
            String explanation=view.slateSet()?"Issue the chosen papers and draw who learns each secret.":"Seat volunteers first. Draw names if the number of volunteers and places differ.";
            button(label+"…",x+half+4,footer,half,()->client.setScreen(new ConfirmScreen(ok->{
                client.setScreen(this);
                if(ok)send(action);
            },Text.literal(label+"?"),Text.literal(explanation)))).active=pending==null&&(view.slateSet()?view.canStart():view.canSetSlate());
        }
    }
}
