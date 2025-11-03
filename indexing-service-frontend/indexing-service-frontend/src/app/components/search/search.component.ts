import { Component, Output, EventEmitter, OnInit } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ButtonModule } from 'primeng/button';
import { InputTextModule } from 'primeng/inputtext';
import { ApiService } from '../../services/api.service';

@Component({
  selector: 'app-search',
  standalone: true,
  imports: [CommonModule, FormsModule, ButtonModule, InputTextModule],
  templateUrl: './search.component.html',
  styleUrl: './search.component.scss'
})
export class SearchComponent implements OnInit {
  searchQuery: string = '';
  suggestions: string[] = [];
  showSuggestions: boolean = false;
  loading: boolean = false;

  @Output() onSearch = new EventEmitter<string>();
  @Output() onClear = new EventEmitter<void>();

  constructor(private apiService: ApiService) {}

  ngOnInit() {}

  search() {
    if (this.searchQuery.trim()) {
      this.onSearch.emit(this.searchQuery);
      this.showSuggestions = false;
      this.suggestions = [];
    }
  }

  getSuggestions() {
    if (this.searchQuery.trim().length < 2) {
      this.suggestions = [];
      this.showSuggestions = false;
      return;
    }

    this.loading = true;
    this.apiService.getSuggestions(this.searchQuery, 10).subscribe(
      (response) => {
        this.suggestions = response.suggestions || [];
        this.showSuggestions = this.suggestions.length > 0;
        this.loading = false;
      },
      (error) => {
        this.loading = false;
        this.suggestions = [];
        this.showSuggestions = false;
      }
    );
  }

  selectSuggestion(suggestion: string) {
    this.searchQuery = suggestion;
    this.showSuggestions = false;
    this.suggestions = [];
    this.search();
  }

  clearSearch() {
    this.searchQuery = '';
    this.suggestions = [];
    this.showSuggestions = false;
    this.onClear.emit();
  }

  onKeyPress(event: KeyboardEvent) {
    if (event.key === 'Enter') {
      this.search();
    }
  }

  onInputChange() {
    this.getSuggestions();
  }
}
