interface Precipitation {
  precipitation: string;
  precipitationProbability?: number | null;
  precipitationType: string;
  precipitationTypeDescription?: string;
}

export function precipitationProbabilityLabel({ precipitationProbability }: Precipitation) {
  return precipitationProbability == null ? '강수확률 정보 없음' : `강수확률 ${Math.round(precipitationProbability)}%`;
}

// 비나 눈이 예보되면 종류와 양을 함께 보여준다. 예: "눈 1mm 미만"
export function precipitationLabel({ precipitation, precipitationType, precipitationTypeDescription }: Precipitation) {
  if (precipitationType === 'NONE' || !precipitationTypeDescription) return precipitation;
  return `${precipitationTypeDescription} ${precipitation}`;
}
