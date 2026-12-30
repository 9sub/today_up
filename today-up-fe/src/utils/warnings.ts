import type { Warning } from '../types/warningTypes';

export interface WarningGroup extends Warning {
  // 같은 자리끼리 짝이다.
  regionIds: string[];
  regionNames: string[];
  // 구역마다 발효 시각이 다르면 false다. 이때는 시각 대신 "발효 중"으로 적는다.
  hasSameStart: boolean;
}

// 이미 발효 중이면 특보 이름과 해제 예고가 같은 구역을, 아직이면 발효 시각까지 같은 구역을 한 줄로 묶는다.
// 서버가 정한 순서는 지킨다.
export function groupWarnings(warnings: Warning[]): WarningGroup[] {
  const groups = new Map<string, WarningGroup>();
  for (const warning of warnings) {
    const start = warning.inEffect ? '' : `${warning.effectiveFrom}~${warning.effectiveTo}`;
    const key = [warning.title, start, warning.releaseFrom, warning.releaseUntil].join('|');
    const group = groups.get(key);
    if (!group) {
      groups.set(key, { ...warning, regionIds: [warning.regionId], regionNames: [warning.regionName], hasSameStart: true });
      continue;
    }
    group.regionIds.push(warning.regionId);
    group.regionNames.push(warning.regionName);
    group.hasSameStart &&= group.effectiveFrom === warning.effectiveFrom;
  }
  return [...groups.values()];
}

export function isSevere(warning: Warning) {
  return warning.level === 'WARNING' || warning.level === 'SEVERE_WARNING';
}

// 예: 오늘 09:00부터 / 발효 중 / 내일 00~06시 사이 발효 예상
export function effectiveLabel(warning: WarningGroup, now = new Date()) {
  if (!warning.hasSameStart) return '발효 중';
  if (warning.level !== 'PRELIMINARY') return `${pointLabel(warning.effectiveFrom, now)}부터`;
  if (!warning.effectiveTo) return `${pointLabel(warning.effectiveFrom, now)} 발효 예상`;
  return `${rangeLabel(warning.effectiveFrom, warning.effectiveTo, now)} 사이 발효 예상`;
}

// 예: 내일 09~12시 해제 예고. 예비특보에는 아직 해제 예고가 없으므로 비운다.
export function releaseLabel(warning: Warning, now = new Date()) {
  if (warning.level === 'PRELIMINARY') return '';
  if (!warning.releaseFrom || !warning.releaseUntil) return '해제 예고 없음';
  return `${rangeLabel(warning.releaseFrom, warning.releaseUntil, now)} 해제 예고`;
}

export function checkedAtLabel(checkedAt: string | null | undefined, now = new Date()) {
  return checkedAt ? `${pointLabel(checkedAt, now)} 확인` : '';
}

function pointLabel(value: string, now: Date) {
  const date = new Date(value);
  return `${dayLabel(date, now)} ${twoDigits(date.getHours())}:${twoDigits(date.getMinutes())}`;
}

function rangeLabel(from: string, until: string, now: Date) {
  const start = new Date(from);
  // 자정에 끝나면 다음 날 0시가 아니라 그날 24시로 적는다.
  const endHour = new Date(until).getHours() || 24;
  return `${dayLabel(start, now)} ${twoDigits(start.getHours())}~${twoDigits(endHour)}시`;
}

function dayLabel(date: Date, now: Date) {
  const days = Math.round((startOfDay(date) - startOfDay(now)) / 86_400_000);
  if (days === 0) return '오늘';
  if (days === 1) return '내일';
  return `${date.getMonth() + 1}월 ${date.getDate()}일`;
}

function startOfDay(date: Date) {
  return new Date(date.getFullYear(), date.getMonth(), date.getDate()).getTime();
}

function twoDigits(value: number) {
  return String(value).padStart(2, '0');
}
