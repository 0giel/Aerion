import { beforeEach, describe, expect, it, vi } from "vitest";

const themes = vi.hoisted(() => ({ moves: true, active: { motion: { speed: 1 } } }));
vi.mock("./theme/engine.svelte", () => ({ themes }));
import { enter, fadeAway, leave, moving, type Entrance } from "./motion";

const element = () => ({ animate: vi.fn() });
const show = (node: object, how?: Entrance) => enter(how)(node as HTMLElement);

describe("enter", () => {
  beforeEach(() => {
    themes.moves = true;
    themes.active.motion.speed = 1;
  });

  it("comes in once, and again only for something else", () => {
    const node = element();
    show(node, { of: "a" });
    show(node, { of: "a" });
    expect(node.animate).toHaveBeenCalledTimes(1);
    show(node, { of: "b" });
    expect(node.animate).toHaveBeenCalledTimes(2);
  });

  it("may leave its first time to the page around it", () => {
    const node = element();
    show(node, { of: "a", first: false });
    expect(node.animate).not.toHaveBeenCalled();
    show(node, { of: "b", first: false });
    expect(node.animate).toHaveBeenCalledTimes(1);
  });

  it("comes later the further it is in a row, but never waits long", () => {
    const delay = (at: number) => {
      const node = element();
      show(node, { at });
      return node.animate.mock.calls[0][1].delay as number;
    };
    expect(delay(0)).toBe(0);
    expect(delay(2)).toBeGreaterThan(delay(1));
    expect(delay(50)).toBeLessThan(300);
  });

  it("follows the theme's speed and stays still without animations", () => {
    themes.active.motion.speed = 2;
    const fast = moving();
    themes.active.motion.speed = 1;
    expect(moving()).toBe(fast * 2);
    themes.moves = false;
    const node = element();
    show(node);
    expect(node.animate).not.toHaveBeenCalled();
    expect(moving()).toBe(0);
  });
});

describe("leaving", () => {
  const closed = () => ({
    animate: vi.fn(() => ({ finished: Promise.resolve() })),
    classList: { add: vi.fn() },
    isConnected: true,
    remove: vi.fn(),
  });

  it("is quicker than coming, and at once without animations", () => {
    themes.moves = true;
    expect(leave({} as Element).duration).toBeLessThan(moving());
    themes.moves = false;
    expect(leave({} as Element).duration).toBe(0);
  });

  it("removes what has faded away", async () => {
    themes.moves = true;
    const node = closed();
    fadeAway(node as unknown as HTMLElement);
    expect(node.remove).not.toHaveBeenCalled();
    await Promise.resolve();
    expect(node.remove).toHaveBeenCalledTimes(1);

    themes.moves = false;
    const still = closed();
    fadeAway(still as unknown as HTMLElement);
    expect(still.animate).not.toHaveBeenCalled();
    expect(still.remove).toHaveBeenCalledTimes(1);
  });
});
