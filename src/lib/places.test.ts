import { describe, expect, it } from "vitest";
import type { Instance } from "./api";
import type { Place, View } from "./bindings";
import { fillSize, isServer, pictureOf } from "./places";

const instance = (id: string, banner: string | null = null) => ({ id, banner }) as Instance;
const view = (name: string): View => ({ name, made: 1 });
const place = (instanceId: string, name: string, seen: View | null): Place => ({
  instanceId,
  kind: "world",
  key: name,
  name,
  lastPlayed: 1,
  view: seen,
});

describe("the picture of a place or an instance", () => {
  const seen = view("seen:1.jpg");
  const shot = view("shot:1.png");
  const dark = place("A", "Noc", null);
  const found = { places: [dark, place("A", "Las", seen)], views: { A: shot, B: shot } };

  it("shows a place as it looked, else what the player chose or the instance's picture", () => {
    expect(pictureOf(instance("A", "file:x.png"), found.places[1], found)).toEqual({ view: seen });
    expect(pictureOf(instance("A", "file:x.png"), dark, found)).toEqual({ banner: "file:x.png" });
    // Not another world's picture: that would say it is this one.
    expect(pictureOf(instance("A"), dark, found)).toEqual({ view: shot });
  });

  it("shows an instance by the player's choice, else by its newest place with a picture", () => {
    expect(pictureOf(instance("A", "file:x.png"), null, found)).toEqual({ banner: "file:x.png" });
    expect(pictureOf(instance("A"), null, found)).toEqual({ view: seen });
    expect(pictureOf(instance("B"), null, found)).toEqual({ view: shot });
    expect(pictureOf(instance("C"), null, found)).toBeNull();
  });
});

describe("the server a place is", () => {
  it("goes by the host, with or without a port, and never by a world's name", () => {
    const server = { ...place("A", "Mc.Example.net:25566", null), kind: "server" as const };
    expect(isServer(server, "mc.example.net")).toBe(true);
    expect(isServer(server, "example.net")).toBe(false);
    expect(isServer(place("A", "mc.example.net", null), "mc.example.net")).toBe(false);
  });
});

describe("the size of a picture that fills the window", () => {
  it("covers the window, in steps", () => {
    expect(fillSize(1540, 693)).toBe("1600x960");
    expect(fillSize(1600, 960)).toBe("1600x960");
    expect(fillSize(3440, 1352)).toBe("3520x1600");
  });
  it("is never nothing (a minimized window)", () => {
    expect(fillSize(0, 0)).toBe("320x320");
  });
});
