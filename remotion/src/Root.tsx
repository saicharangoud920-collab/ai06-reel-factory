import React from "react";
import { CalculateMetadataFunction, Composition } from "remotion";
import { Reel } from "./Reel";
import { Banter, BanterProps } from "./Banter";
import { ReelProps } from "./types";

const calculateMetadata: CalculateMetadataFunction<ReelProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});

const empty: ReelProps = { id: "preview", day: 1, total: 90, scenes: [], words: [], sfx: [], music: null };

const banterMeta: CalculateMetadataFunction<BanterProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});
const banterEmpty: BanterProps = { total: 90, title: "", names: ["A", "B"], lines: [], music: null, outro: "" };

export const Root: React.FC = () => (
  <>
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
