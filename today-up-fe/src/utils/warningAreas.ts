import cities from '../assets/warning-cities.json';

/** 화면에 한 이름으로 적는 지역. 특보구역 하나이거나, 구역을 모두 합친 시군이다. */
export interface WarningArea {
  name: string;
  // 지도에는 첫 구역에 이름을 적는다.
  regionIds: string[];
}

// 구역 번호의 앞자리로 시도를 찾는다. 앞에 있는 것을 먼저 본다.
const PROVINCES: Array<[prefixes: string[], name: string]> = [
  [['L111', 'L1010900', 'L1013600', 'L1014200', 'L1014300'], '인천'], // 강화군, 옹진군, 백령도.대청도, 연평도.우도
  [['L1030100'], '대전'],
  [['L114', 'L1070200'], '대구'], // 군위군
  [['L10825', 'L10826', 'L10827'], '부산'],
  [['L10828', 'L10829'], '울산'],
  [['L11801'], '광주'],
  [['L110'], '서울'],
  [['L117'], '세종'],
  [['L101'], '경기'],
  [['L102'], '강원'],
  [['L103'], '충남'],
  [['L104'], '충북'],
  [['L106'], '전북'],
  [['L107'], '경북'],
  [['L108'], '경남'],
  [['L109'], '제주'],
  [['L118'], '전남'],
];

/**
 * 한 시군의 구역이 모두 warnedIds에 있으면 시군 이름 하나로 합친다.
 * 일부만 있으면 특보가 없는 곳까지 있는 것처럼 보이므로 구역 이름을 그대로 둔다.
 */
export function mergeAreas(regions: Array<{ id: string; name: string }>, warnedIds: ReadonlySet<string>): WarningArea[] {
  const areas = new Map<string, WarningArea>();
  for (const { id, name } of regions) {
    // 제주도산지만 제주시와 서귀포시 두 곳에 걸쳐 있다.
    const containing = cities.filter((city) => city.regionIds.includes(id));
    const whole = containing.filter((city) => city.regionIds.every((regionId) => warnedIds.has(regionId)));
    whole.forEach((city) => areas.set(city.regionIds[0], city));
    if (!whole.length || whole.length < containing.length) areas.set(id, { name, regionIds: [id] });
  }
  return [...areas.values()];
}

/** 지역이 많은 시도부터, 시도 안에서는 가나다순. */
export function groupByProvince(areas: WarningArea[]) {
  const groups = new Map<string, WarningArea[]>();
  for (const area of areas) {
    const [id] = area.regionIds;
    const province = PROVINCES.find(([prefixes]) => prefixes.some((prefix) => id.startsWith(prefix)))?.[1] ?? '기타';
    groups.set(province, [...(groups.get(province) ?? []), area]);
  }
  return [...groups]
    .map(([province, members]) => ({ province, names: members.map((area) => area.name).sort((a, b) => a.localeCompare(b, 'ko')) }))
    .sort((a, b) => b.names.length - a.names.length);
}
