export interface Warning {
  title: string;
  // 강풍, 건조처럼 수준을 뺀 종류.
  type: string;
  level: 'PRELIMINARY' | 'ADVISORY' | 'WARNING' | 'SEVERE_WARNING';
  regionId: string;
  regionName: string;
  inEffect: boolean;
  announcedAt: string;
  effectiveFrom: string;
  effectiveTo: string | null;
  releaseFrom: string | null;
  releaseUntil: string | null;
}

export interface MountainWarnings {
  mountainId: number;
  mountainName: string;
  warnings: Warning[];
}

export interface MountainLocation {
  mountainId: number;
  mountainName: string;
  latitude: number;
  longitude: number;
}

export interface CurrentWarnings {
  checkedAt: string | null;
  available: boolean;
  mountains: MountainWarnings[];
  otherRegions: Warning[];
  // 특보가 없는 산도 들어 있다.
  mountainLocations: MountainLocation[];
}

export interface CourseWarnings {
  checkedAt: string | null;
  available: boolean;
  duringHike: Warning[];
  releasedBeforeStart: Warning[];
}

// [왼쪽, 위, 오른쪽, 아래]
export type MapBox = [number, number, number, number];

// today-up-be/tools/build_warning_region_map.py가 만든 파일의 모양이다.
export interface WarningRegions {
  validAt: string;
  projection: { west: number; north: number; xScale: number; yScale: number };
  provinceLines: string;
  regions: Record<string, { path: string; box: MapBox; mainBox: MapBox; label: [number, number] }>;
}
