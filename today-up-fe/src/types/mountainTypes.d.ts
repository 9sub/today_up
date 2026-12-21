export interface MountainData {
    mountainId: number;
    mountainName: string;
    mountainImageUrl: string;
    mountainDescription: string;
    weatherMetric: {
        dateTime: string;
        precipitationType: string;
        precipitationTypeDescription?: string;
        sky: string;
        temperature: number;
        windSpeed: number;
        precipitation: string;
        precipitationProbability?: number | null;
        humidity: number;
    } | null;
}

export interface MountainCourse {
    courseId: number;
    courseName: string;
}
