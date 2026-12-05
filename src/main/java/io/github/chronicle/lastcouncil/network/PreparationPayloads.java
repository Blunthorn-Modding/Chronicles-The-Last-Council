package io.github.chronicle.lastcouncil.network;

import com.google.gson.Gson;
import io.github.chronicle.core.books.BookConfig;
import io.github.chronicle.lastcouncil.content.HousePreparation.Draft;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.network.packet.CustomPayload.Id;
import net.minecraft.util.Identifier;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Private player replies and a separate, public-information readiness projection. */
public final class PreparationPayloads {
    private static final Gson JSON=new com.google.gson.GsonBuilder().disableHtmlEscaping().create();
    private PreparationPayloads() { }

    public enum Pool { HOUSE, GENERAL, GOALS, CROWN }
    public enum HostAction { OPEN, SET_SLATE, START }

    public record Request(UUID request,Pool pool,int page,String catalogue,Draft expected,Draft save,
                          String houseSecret,String generalSecret) implements CustomPayload {
        public Request {
            Objects.requireNonNull(request);
            Objects.requireNonNull(pool);
            if(page<0||page>32||catalogue==null||catalogue.length()>64||houseSecret==null||houseSecret.length()>256
                    ||generalSecret==null||generalSecret.length()>256)throw new IllegalArgumentException("Invalid paper request.");
        }
        public static final Id<Request> ID=id("prepare_papers_request");
        public static final PacketCodec<RegistryByteBuf,Request> CODEC=codec(Request.class,4096);
        @Override public Id<Request> getId(){return ID;}
    }

    public record Option(String id,String text,boolean positive) { }

    public record View(UUID request,Pool pool,int page,int pages,String catalogue,String house,String title,
                       int goalCount,Draft saved,List<Option> options,List<String> invalidGoals,
                       boolean slateSet,boolean candidate,String message) implements CustomPayload {
        public View {
            options=List.copyOf(options);
            invalidGoals=List.copyOf(invalidGoals);
            if(options.size()>8||invalidGoals.size()>4)throw new IllegalArgumentException("Invalid paper page.");
        }
        public static final Id<View> ID=id("prepare_papers_view");
        public static final PacketCodec<RegistryByteBuf,View> CODEC=codec(View.class,90000);
        @Override public Id<View> getId(){return ID;}
    }

    public record HostRequest(UUID request,HostAction action,long revision) implements CustomPayload {
        public HostRequest {Objects.requireNonNull(request);Objects.requireNonNull(action);}
        public static final Id<HostRequest> ID=id("prepare_host_request");
        public static final PacketCodec<RegistryByteBuf,HostRequest> CODEC=codec(HostRequest.class,512);
        @Override public Id<HostRequest> getId(){return ID;}
    }

    public record ReadyHouse(String name,String representative,String status,boolean candidate) { }

    public record HostView(UUID request,long revision,List<ReadyHouse> houses,int players,int volunteers,int seats,
                           boolean slateSet,boolean canSetSlate,boolean canStart,String problem,String message) implements CustomPayload {
        public HostView {houses=List.copyOf(houses);if(houses.size()>32)throw new IllegalArgumentException("Invalid readiness list.");}
        public static final Id<HostView> ID=id("prepare_host_view");
        public static final PacketCodec<RegistryByteBuf,HostView> CODEC=codec(HostView.class,24000);
        @Override public Id<HostView> getId(){return ID;}
    }

    public static void register() {
        PayloadTypeRegistry.playC2S().register(Request.ID,Request.CODEC);
        PayloadTypeRegistry.playS2C().register(View.ID,View.CODEC);
        PayloadTypeRegistry.playC2S().register(HostRequest.ID,HostRequest.CODEC);
        PayloadTypeRegistry.playS2C().register(HostView.ID,HostView.CODEC);
    }

    private static <T extends CustomPayload> Id<T> id(String key){return new Id<>(Identifier.of("last_council",key));}
    private static <T> PacketCodec<RegistryByteBuf,T> codec(Class<T> type,int limit) {
        return PacketCodec.ofStatic((buf,value)->buf.writeString(JSON.toJson(value),limit),
                buf->JSON.fromJson(BookConfig.strictObject(buf.readString(limit)),type));
    }
}
