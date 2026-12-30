export interface HikingParticipant {
  id: number;
  name: string;
  joinOrder: number;
}

export interface HikingCandidate {
  id: number;
  mountainId: number;
  mountainName: string;
  mountainImageUrl: string | null;
  courseId: number;
  courseName: string;
  startAt: string;
  past: boolean;
  participantIds: number[];
}

export interface HikingPlan {
  linkToken: string;
  title: string;
  hostName: string;
  host: boolean;
  myParticipantId: number | null;
  confirmedCandidateId: number | null;
  participants: HikingParticipant[];
  candidates: HikingCandidate[];
}

// 아직 서버에 보내지 않은 후보. 목록에 바로 보여 주려고 이름과 사진도 함께 들고 있는다.
export type HikingCandidateDraft = Pick<
  HikingCandidate,
  'mountainName' | 'mountainImageUrl' | 'courseId' | 'courseName' | 'startAt'
>;
