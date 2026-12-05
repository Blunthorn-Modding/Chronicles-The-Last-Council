package io.github.chronicle.lastcouncil.client;
import net.minecraft.client.gui.screen.Screen;
import io.github.chronicle.lastcouncil.network.ProceedingsPayloads.*;
import java.util.*;
import io.github.chronicle.lastcouncil.rebellion.RebellionService.Target;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.gui.widget.EditBoxWidget;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.tooltip.Tooltip;
import net.minecraft.text.Text;
final class MotionDraftScreen extends CouncilScreen {
    interface Submit {
        void accept(String title,String body,boolean secret,boolean thirds,Category category,String realm,long revision,List<Target> targets);
    }
    interface LegacySubmit { void accept(String title,String body,boolean secret,boolean thirds); }
    private final Submit submit;
    private String name="",content="";
    private boolean secret,thirds;
    private Category category=Category.GENERAL;
    private RealmChoice realm;
    private List<RealmChoice> realms;
    private List<ReinstatementChoice> rebelHouses;
    private ButtonWidget choiceButton;
    private final Set<String> selectedHouses=new LinkedHashSet<>();
    MotionDraftScreen(Screen parent,LegacySubmit submit) { this(parent,List.of(),List.of(),(title,body,secret,thirds,category,realm,revision,targets)->submit.accept(title,body,secret,thirds)); }
    MotionDraftScreen(Screen parent,List<RealmChoice> realms,List<ReinstatementChoice> rebelHouses,Submit submit) {
        super("Motion draft",parent);
        this.submit=submit; this.realms=List.copyOf(realms); this.rebelHouses=List.copyOf(rebelHouses);
    }
    @Override protected void init() {
        frame();
        boolean compact=panelHeight<260;
        int x=left+12,w=panelWidth-24,y=top+(compact?42:49);
        TextFieldWidget titleField=addDrawableChild(new TextFieldWidget(textRenderer,x,y,w,20,Text.literal("Title")));
        titleField.setMaxLength(320);
        titleField.setText(name);
        titleField.setChangedListener(s->name=s);
        y=top+(compact?76:88);
        int editorHeight=Math.max(compact?24:30,panelHeight-226);
        EditBoxWidget bodyField=addDrawableChild(EditBoxWidget.builder().build(textRenderer,w,editorHeight,
                Text.literal("Motion text")));
        bodyField.setPosition(x,y);
        bodyField.setMaxLength(8192);
        bodyField.setText(content);
        bodyField.setChangeListener(s->content=s);
        y+=editorHeight+16;
        int half=(w-4)/2;
        button("Category: "+categoryLabel(category),x,y,w,()->choose("Motion category",List.of(new Choice("GENERAL","General"),new Choice("DECLARE_WAR","Declare foreign war"),new Choice("MAKE_PEACE","Make peace"),new Choice("REINSTATE_HOUSES","Reinstate Houses")),id->{category=Category.valueOf(id);realm=null;}));
        y+=22;
        choiceButton=null;
        if(category==Category.REINSTATE_HOUSES) {
            int refreshWidth=Math.min(100,w/3);
            choiceButton=button("",x,y,w-refreshWidth-4,this::chooseHouses);
            button("Refresh",x+w-refreshWidth,y,refreshWidth,()->{var owner=ownerBusiness();if(owner!=null)owner.refreshRealms();}).active=ownerBusiness()!=null;
        } else if(category!=Category.GENERAL) {
            int refreshWidth=Math.min(100,w/3);
            choiceButton=button("",x,y,w-refreshWidth-4,this::chooseRealm);
            button("Refresh realms",x+w-refreshWidth,y,refreshWidth,()->{var owner=ownerBusiness();if(owner!=null)owner.refreshRealms();}).active=ownerBusiness()!=null;
        }
        updateChoiceButton();
        y+=22;
        button("Visibility: "+(secret?"Secret":"Public"),x,y,half,()-> {
            secret=!secret; clearAndInit();
        });
        button("Threshold: "+(category!=Category.GENERAL||thirds?"2/3":"Majority"),x+half+4,y,half,()-> {
            thirds=!thirds; clearAndInit();
        }).active=category==Category.GENERAL;
        y+=26;
        button("Submit",x,y,half,()-> {
            if(name.isBlank()||content.isBlank()||name.codePointCount(0,name.length())>160||content.codePointCount(0,content.length())>4096) {
                feedback="Title and text required (maximum 160 and 4096 characters)."; return;
            }
            if(category==Category.REINSTATE_HOUSES&&selectedHouses.isEmpty()){feedback="Choose at least one rebel House.";return;}
            if(category!=Category.GENERAL&&category!=Category.REINSTATE_HOUSES&&realm==null){feedback="Choose an eligible foreign realm.";return;}
            client.setScreen(parent); submit.accept(name,content,secret,category!=Category.GENERAL||thirds,category,realm==null?"":realm.id(),realm==null?0:realm.revision(),category==Category.REINSTATE_HOUSES?rebelHouses.stream().filter(h->selectedHouses.contains(h.houseId())).map(ReinstatementChoice::target).toList():List.of());
        });
        button("Cancel",x+half+4,y,half,this::close);
    }
    CouncilBusinessScreen ownerBusiness(){return parent instanceof CouncilBusinessScreen business?business:null;}
    void refreshRealms(List<RealmChoice> choices,List<ReinstatementChoice> houses){
        if(realms.equals(choices)&&rebelHouses.equals(houses))return;
        rebelHouses=List.copyOf(houses); selectedHouses.retainAll(houses.stream().map(ReinstatementChoice::houseId).toList());
        realms=List.copyOf(choices);
        if(realm!=null)selectRealm(realm.id());
        updateChoiceButton();
    }
    private void updateChoiceButton(){
        if(choiceButton==null)return;
        boolean reinstatement=category==Category.REINSTATE_HOUSES;
        String label=reinstatement?"Houses: "+selectedHouses.size()+" selected..."
                :realm==null?"Choose foreign realm...":realm.name();
        choiceButton.setMessage(Text.literal(textRenderer.trimToWidth(label,choiceButton.getWidth()-8)));
        choiceButton.setTooltip(Tooltip.of(Text.literal(label)));
        choiceButton.active=reinstatement?!rebelHouses.isEmpty():!eligibleRealms().isEmpty();
    }
    private List<RealmChoice> eligibleRealms(){
        return realms.stream().filter(r->r.atWar()==(category==Category.MAKE_PEACE)).toList();
    }
    private void selectRealm(String id) {
        realm=eligibleRealms().stream().filter(r->r.id().equals(id)).findFirst().orElse(null);
    }
    private void chooseRealm(){
        choose("Choose foreign realm",eligibleRealms().stream().map(r->new Choice(r.id(),r.name())).toList(),this::selectRealm);
    }
    void refused(String message){feedback=message;}
    @Override public void close(){if(parent instanceof CouncilBusinessScreen business)business.discardDraft(this);super.close();}
    private void chooseHouses(){
        choose("Toggle rebel House",rebelHouses.stream().map(h->new Choice(h.houseId(),(selectedHouses.contains(h.houseId())?"[x] ":"[ ] ")+h.title())).toList(),id->{
            if(rebelHouses.stream().noneMatch(h->h.houseId().equals(id)))return;
            if(!selectedHouses.add(id))selectedHouses.remove(id);
        });
    }
    private static String categoryLabel(Category c){return switch(c){case GENERAL->"General";case DECLARE_WAR->"Declare foreign war";case MAKE_PEACE->"Make peace";case REINSTATE_HOUSES->"Reinstate Houses";};}
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta) {
        super.render(context,mouseX,mouseY,delta);
        context.drawTextWithShadow(textRenderer,Text.literal("Title"),left+12,top+(panelHeight<260?30:36),0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer,Text.literal("Proposal"),left+12,top+(panelHeight<260?64:76),0xFFFFFFFF);
    }
}
