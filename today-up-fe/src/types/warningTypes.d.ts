export interface Warning {
  title: string;
  level: 'PRELIMINARY' | 'ADVISORY' | 'WARNING' | 'SEVERE_WARNING';
  regionName: string;
  inEffect: boolean;
  announcedAt: string;
  effectiveFrom: string;
  effectiveTo: string | null;
  releaseFrom: string | null;
  releaseUntil: string | null;
}

export interface CurrentWarnings {
  checkedAt: string | null;
  available: boolean;
  mountains: Array<{ mountainId: number; mountainName: string; warnings: Warning[] }>;
  otherRegions: Warning[];
}

export interface CourseWarnings {
  checkedAt: string | null;
  available: boolean;
  duringHike: Warning[];
  releasedBeforeStart: Warning[];
}
