import type { MapBox, Warning } from '../types/warningTypes';

export interface MapView {
  scale: number;
  x: number;
  y: number;
}

export interface MapLabel {
  text: string;
  x: number;
  y: number;
}

const LEVELS: Warning['level'][] = ['PRELIMINARY', 'ADVISORY', 'WARNING', 'SEVERE_WARNING'];
// 약 60km. 작은 구역 하나만 골라도 주변이 함께 보이게 이보다 더 확대하지 않는다.
const MIN_VIEW_SIZE = 1100;
// WarningMap의 글자 크기와 같아야 한다(px).
const FONT_SIZE = 13;
export const MINOR_FONT_SIZE = 11;
// 구역 옆에 적은 이름은 이웃 구역을 가린다. 구역이 많으면 안에 들어가는 이름만 적는다.
const MAX_REGIONS_WITH_SIDE_LABELS = 12;

/** 클수록 심하다. */
export function severity(level: Warning['level']) {
  return LEVELS.indexOf(level);
}

export function unionBox(boxes: MapBox[]): MapBox {
  return [
    Math.min(...boxes.map((box) => box[0])),
    Math.min(...boxes.map((box) => box[1])),
    Math.max(...boxes.map((box) => box[2])),
    Math.max(...boxes.map((box) => box[3])),
  ];
}

/** box가 가운데에 모두 들어오는 배율과 위치. margin은 box 크기에 대한 비율이다. */
export function fitView([left, top, right, bottom]: MapBox, width: number, height: number, margin: number): MapView {
  const boxWidth = Math.max((right - left) * (1 + margin * 2), MIN_VIEW_SIZE);
  const boxHeight = Math.max((bottom - top) * (1 + margin * 2), MIN_VIEW_SIZE);
  const scale = Math.min(width / boxWidth, height / boxHeight);
  return {
    scale,
    x: width / 2 - ((left + right) / 2) * scale,
    y: height / 2 - ((top + bottom) / 2) * scale,
  };
}

export function toScreenBox([left, top, right, bottom]: MapBox, view: MapView): MapBox {
  return [
    left * view.scale + view.x,
    top * view.scale + view.y,
    right * view.scale + view.x,
    bottom * view.scale + view.y,
  ];
}

/** 이름표끼리 겹치지 않는 자리를 찾는다. 자리가 없는 이름은 적지 않는다. */
export class LabelPlacer {
  private readonly width: number;
  private readonly height: number;
  private readonly taken: MapBox[];

  // taken은 이름을 적으면 안 되는 자리다(산 표시, 버튼).
  constructor(width: number, height: number, taken: MapBox[]) {
    this.width = width;
    this.height = height;
    this.taken = [...taken];
  }

  /** 점 표시 옆에 적는다. */
  placeBeside(text: string, x: number, y: number, gap: number, fontSize = FONT_SIZE): MapLabel | null {
    const half = textWidth(text, fontSize) / 2;
    const side = gap + half;
    const line = gap + fontSize / 2 + 2;
    return this.place(text, [
      [x + side, y], [x - side, y],
      [x + side, y + 4], [x + side, y - 4], [x - side, y + 4], [x - side, y - 4],
      [x, y - line], [x, y + line],
      [x + half, y - line], [x - half, y - line], [x + half, y + line], [x - half, y + line],
    ], fontSize);
  }

  placeRegions(regions: Array<{ name: string; box: MapBox; x: number; y: number }>): MapLabel[] {
    const area = ([left, top, right, bottom]: MapBox) => (right - left) * (bottom - top);
    const canUseSides = regions.length <= MAX_REGIONS_WITH_SIDE_LABELS;
    return [...regions]
      .sort((a, b) => area(b.box) - area(a.box))
      .map(({ name, box: [left, top, right, bottom], x, y }) => {
        const width = textWidth(name);
        const spots: Array<[number, number]> = [];
        if (right - left > width && bottom - top > FONT_SIZE + 3) {
          spots.push([x, y], [x, y - 13], [x, y + 13], [x, y - 20], [x, y + 20]);
        }
        if (canUseSides) {
          // 같은 높이에 다른 구역이 있으면 그보다 바깥쪽에만 적는다. 안쪽에 적으면 그 구역의 이름으로 보인다.
          const beside = regions.filter(({ box }) => box[1] <= y && y <= box[3]);
          const center = beside.reduce((sum, region) => sum + region.x, 0) / beside.length;
          for (const shift of [0, -10, 10, -19, 19]) {
            if (x >= center) spots.push([right + 7 + width / 2, y + shift]);
            if (x <= center) spots.push([left - 7 - width / 2, y + shift]);
          }
        }
        return this.place(name, spots);
      })
      .filter((label) => label !== null);
  }

  private place(text: string, spots: Array<[number, number]>, fontSize = FONT_SIZE): MapLabel | null {
    const half = textWidth(text, fontSize) / 2;
    const halfHeight = fontSize / 2 + 1.5;
    for (const [x, y] of spots) {
      const box: MapBox = [x - half, y - halfHeight, x + half, y + halfHeight];
      const isInside = box[0] >= 4 && box[1] >= 4 && box[2] <= this.width - 4 && box[3] <= this.height - 4;
      if (!isInside || this.taken.some((other) => overlaps(box, other))) continue;
      this.taken.push(box);
      return { text, x, y };
    }
    return null;
  }
}

function overlaps(a: MapBox, b: MapBox) {
  return a[0] < b[2] && b[0] < a[2] && a[1] < b[3] && b[1] < a[3];
}

// 한글은 거의 같은 폭이라 재지 않고 어림한다.
function textWidth(text: string, fontSize = FONT_SIZE) {
  return [...text].reduce((width, char) => width + (/[가-힣]/.test(char) ? 0.92 : 0.46) * fontSize, 2);
}
