package ch.lupogryph;

import ch.lupogryph.Game.State;
import io.smallrye.common.annotation.Blocking;
import io.smallrye.mutiny.Multi;
import jakarta.inject.Inject;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import org.jboss.resteasy.reactive.RestStreamElementType;

import java.net.URI;

@Path("/")
public class GameResource {

    @Inject
    Game game;

    @GET
    public Response home() {
        return Response.seeOther(URI.create("/index.xhtml")).build();
    }

    @GET
    @Path("api/state")
    @Produces(MediaType.APPLICATION_JSON)
    public State state() {
        return game.state();
    }

    @GET
    @Path("api/stream")
    @Produces(MediaType.SERVER_SENT_EVENTS)
    @RestStreamElementType(MediaType.APPLICATION_JSON)
    @Blocking
    public Multi<State> stream() {
        return Multi.createBy().concatenating().streams(Multi.createFrom().item(game.state()), game.events());
    }

    @POST
    @Path("api/start")
    @Produces(MediaType.APPLICATION_JSON)
    public State start() {
        return game.start();
    }

    @POST
    @Path("api/reset")
    @Produces(MediaType.APPLICATION_JSON)
    public State reset() {
        return game.reset();
    }

    @POST
    @Path("api/buy/{symbol}/{qty}")
    @Produces(MediaType.APPLICATION_JSON)
    public State buy(@PathParam("symbol") String symbol, @PathParam("qty") long qty) {
        return game.buy(symbol, qty);
    }

    @POST
    @Path("api/sell/{symbol}/{qty}")
    @Produces(MediaType.APPLICATION_JSON)
    public State sell(@PathParam("symbol") String symbol, @PathParam("qty") long qty) {
        return game.sell(symbol, qty);
    }
}
