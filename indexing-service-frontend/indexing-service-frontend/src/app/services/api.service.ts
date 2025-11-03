import { Injectable } from '@angular/core';
import { HttpClient, HttpParams } from '@angular/common/http';
import { Observable } from 'rxjs';

@Injectable({
  providedIn: 'root'
})
export class ApiService {

  private apiUrl = 'http://localhost:8080/api/v1';

  constructor(private http: HttpClient) { }

  loadCsv(csvData: string[][]): Observable<any> {
    return this.http.post(`${this.apiUrl}/index/load`, { csvData });
  }

  loadCsvChunk(csvData: string[][], chunkNumber: number, totalChunks: number) {
    return this.http.post<any>(`${this.apiUrl}/index/load/chunk`, {
      csvData,
      chunkNumber,
      totalChunks
    });
  }

  getAllProducts(page: number, pageSize: number) {
    return this.http.get<any>(`${this.apiUrl}/products/all?page=${page}&pageSize=${pageSize}`);
  }

  search(query: string, page: number = 0, pageSize: number = 20): Observable<any> {
    const params = new HttpParams()
      .set('q', query)
      .set('page', page.toString())
      .set('pageSize', pageSize.toString());

    return this.http.get(`${this.apiUrl}/search`, { params });
  }

  getSuggestions(query: string, limit: number = 10) {
    return this.http.get<any>(`${this.apiUrl}/suggest?q=${encodeURIComponent(query)}&limit=${limit}`);
  }

  clearDatabase(): Observable<any> {
    return this.http.delete<any>(`${this.apiUrl}/database/clear`);
  }

  getMetrics(): Observable<any> {
    return this.http.get<any>(`${this.apiUrl}/metrics`);
  }

}
