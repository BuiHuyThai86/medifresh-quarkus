package com.haui.controller;

import jakarta.annotation.security.PermitAll;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.HEAD;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;

import java.util.Map;

@Path("/health")
@PermitAll
public class HealthResource {

    private static final Map<String, String> UP_BODY = Map.of("status", "UP");

    @GET
    @Produces(MediaType.APPLICATION_JSON)
    public Response healthGet() {
        return Response.ok(UP_BODY).build();
    }

    @HEAD
    public Response healthHead() {
        return Response.ok().build();
    }
}
