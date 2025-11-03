import { Component, Input, Output, EventEmitter } from '@angular/core';
import { CommonModule } from '@angular/common';
import { ButtonModule } from 'primeng/button';
import { DialogModule } from 'primeng/dialog';

@Component({
  selector: 'app-metrics-modal',
  standalone: true,
  imports: [CommonModule, ButtonModule, DialogModule],
  templateUrl: './metrics.component.html',
  styleUrl: './metrics.component.scss'
})
export class MetricsComponent {
  @Input() visible: boolean = false;
  @Input() metrics: any = null;
  @Input() loading: boolean = false;
  @Output() onClose = new EventEmitter<void>();
  @Output() onRefresh = new EventEmitter<void>();

  closeModal() {
    this.onClose.emit();
  }

  refresh() {
    this.onRefresh.emit();
  }

  protected readonly parseFloat = parseFloat;
}
