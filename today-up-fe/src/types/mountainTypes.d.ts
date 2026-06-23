export interface MountainData {
    mountainId: number;
    mountainName: string;
    mountainImageUrl: string;
    mountainDescription: string;
    weatherMetric: {
        precipitationType: string;
        sky: string;
        surfaceTemperature: number;
        topTemperature: number;
        surfaceWindSpeed: number;
        topWindSpeed: number;
    };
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
