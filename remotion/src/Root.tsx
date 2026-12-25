import React from "react";
import { CalculateMetadataFunction, Composition } from "remotion";
import { Reel } from "./Reel";
import { Banter, BanterProps } from "./Banter";
import { Banter2, B2Props } from "./Banter2";
import { ReelProps } from "./types";
import { Curio, CurioProps } from "./Curio";

const calculateMetadata: CalculateMetadataFunction<ReelProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});

const empty: ReelProps = { id: "preview", day: 1, total: 90, scenes: [], words: [], sfx: [], music: null };

const banterMeta: CalculateMetadataFunction<BanterProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});
const banterEmpty: BanterProps = { total: 90, title: "", names: ["A", "B"], lines: [], music: null, outro: "" };

const b2Meta: CalculateMetadataFunction<B2Props> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});
const b2Empty: B2Props = { total: 90, lines: [], ambience: null };

const curioMeta: CalculateMetadataFunction<CurioProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});
const curioEmpty: CurioProps = { total: 90, scenes: [], words: [], sfx: [], music: null };

export const Root: React.FC = () => (
  <>
  <Composition
    id="Curio"
    component={Curio}
    durationInFrames={90}
    fps={30}
    width={1080}
    height={1920}
    defaultProps={curioEmpty}
    calculateMetadata={curioMeta}
  />
  <Composition
    id="Banter2"
    component={Banter2}
    durationInFrames={90}
    fps={30}
    width={1080}
    height={1920}
    defaultProps={b2Empty}
    calculateMetadata={b2Meta}
  />
  <Composition
    id="Banter"
    component={Banter}
    durationInFrames={90}
    fps={30}
    width={1080}
    height={1920}
    defaultProps={banterEmpty}
    calculateMetadata={banterMeta}
  />
  <Composition
    id="Reel"
    component={Reel}
    durationInFrames={90}
    fps={30}
    width={1080}
    height={1920}
    defaultProps={empty}
    calculateMetadata={calculateMetadata}
  />
  </>
);
