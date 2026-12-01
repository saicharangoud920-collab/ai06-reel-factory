import React from "react";
import { CalculateMetadataFunction, Composition } from "remotion";
import { Reel } from "./Reel";
import { ReelProps } from "./types";

const calculateMetadata: CalculateMetadataFunction<ReelProps> = async ({ props }) => ({
  durationInFrames: Math.max(30, props.total || 30),
});

const empty: ReelProps = { id: "preview", day: 1, total: 90, scenes: [], words: [], sfx: [], music: null };

export const Root: React.FC = () => (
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
);
