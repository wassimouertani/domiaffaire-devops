import { HttpErrorResponse } from '@angular/common/http';
import { Component, OnInit } from '@angular/core';
import { AccountantServiceService } from 'src/app/core/services/accountant-service.service';
import { DarkModeService } from 'src/app/core/services/dark-mode.service';
import { ToastService } from 'src/app/core/services/toast.service';
import { FiltreConsultation } from '../outils/filtre-consultations';

@Component({
  selector: 'app-validated-consultations',
  templateUrl: './validated-consultations.component.html',
  styleUrls: ['./validated-consultations.component.css']
})
export class ValidatedConsultationsComponent implements OnInit {
  recherche = '';
  filtre: FiltreConsultation = 'All';
  validatedConsultations: any;
  selectedConsultation: any;
  isDetailsModalOpen: boolean = false;
  constructor(
    private accountantService: AccountantServiceService,
    private darkModeService: DarkModeService,
    private toastService:ToastService
  ) {}
  ngOnInit(): void {
    this.getInProgressConsultationRequests();
  }
  getInProgressConsultationRequests() {
    this.accountantService.getAcceptedOrRejectedConsultation().subscribe({
      next: (data: any) => {
        console.log(data);
        this.validatedConsultations = data.map((item: any) => ({
          ...item,
          sentAt: this.parseSentDate(item.sentAt),
          proposedDate: item.proposedDate ? this.parseProposedDate(item.proposedDate) : null,
          finalConsultationDate:item.finalConsultationDate ? this.parseSentDate(item.finalConsultationDate) : null,
        }));
      },
      error: (err: HttpErrorResponse) => {
        console.log(err);
      },
    });
  }
  parseSentDate(dateTimeArray: any[]): Date {
    const [year, month, day, hour, minute, second, milliseconds] =
      dateTimeArray;
    return new Date(
      year,
      month - 1,
      day,
      hour,
      minute,
      second,
      milliseconds / 1000000
    );
  }
  parseProposedDate(dateTimeArray: any[]): Date {
    const [year, month, day, hour, minute] = dateTimeArray;
    return new Date(year, month - 1, day, hour, minute);
  }
  truncateText(text: string): string {
    const maxLength: number = 150; // Set the maximum length before truncating
    if (text.length > maxLength) {
      return text.slice(0, maxLength) + '...';
    } else {
      return text;
    }
  }
  openDetailsModal(item: any) {
    this.selectedConsultation = item;
    this.isDetailsModalOpen = !this.isDetailsModalOpen;
  }
  closeDetailsModal() {
    this.isDetailsModalOpen = !this.isDetailsModalOpen;
  }
  isDarkModeEnabled() {
    return this.darkModeService.isDarkModeEnabled();
  }
}
