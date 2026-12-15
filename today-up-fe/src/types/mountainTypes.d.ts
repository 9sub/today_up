export interface MountainData {
    mountainId: number;
    mountainName: string;
    mountainImageUrl: string;
    mountainDescription: string;
    weatherMetric: {
        dateTime: string;
        precipitationType: string;
        sky: string;
        temperature: number;
        windSpeed: number;
        precipitation: string;
        humidity: number;
    } | null;
    safetyAlert?: {
        type: string;
        level: string;
        message: string;
    };
}

export interface MountainCourse {
    courseId: number;
    courseName: string;
}
