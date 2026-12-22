import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  addTicketPaymentApi,
  assignTicketApi,
  cancelTicketPaymentApi,
  createTicketApi,
  getTicketApi,
  listCustomerTicketsApi,
  listTicketsApi,
  replaceTicketItemsApi,
  transitionTicketApi,
  type AssignmentRole,
  type CreateTicketPayload,
  type PaymentMethod,
  type TicketItemType,
  type TicketListParams,
  type TicketStatus,
} from './api';

export const ticketKeys = {
  all: ['tickets'] as const,
  list: (params: TicketListParams) => ['tickets', 'list', params] as const,
  byCustomer: (customerId: number) => ['tickets', 'customer', customerId] as const,
  detail: (id: number) => ['tickets', 'detail', id] as const,
};

export function useTickets(params: TicketListParams) {
  return useQuery({
    queryKey: ticketKeys.list(params),
    queryFn: () => listTicketsApi(params),
  });
}

export function useCustomerTickets(customerId: number) {
  return useQuery({
    queryKey: ticketKeys.byCustomer(customerId),
    queryFn: () => listCustomerTicketsApi(customerId),
    enabled: Number.isFinite(customerId) && customerId > 0,
  });
}

export function useTicket(id: number) {
  return useQuery({
    queryKey: ticketKeys.detail(id),
    queryFn: () => getTicketApi(id),
    enabled: Number.isFinite(id) && id > 0,
  });
}

export function useCreateTicket() {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: CreateTicketPayload) => createTicketApi(payload),
    onSuccess: () => {
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}

export function useAssignTicket(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (
      assignments: Array<{ employeeId: number; role: AssignmentRole; commissionShare: number }>,
    ) => assignTicketApi(id, assignments),
    onSuccess: (updated) => {
      queryClient.setQueryData(ticketKeys.detail(id), updated);
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}

export function useTransitionTicket(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ to, note }: { to: TicketStatus; note?: string | null }) =>
      transitionTicketApi(id, to, note),
    onSuccess: (updated) => {
      queryClient.setQueryData(ticketKeys.detail(id), updated);
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}

export function useReplaceTicketItems(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({
      items,
      discount,
      vatRate,
    }: {
      items: Array<{
        itemType: TicketItemType;
        partId?: number | null;
        name: string;
        quantity: number;
        unitPrice: number;
      }>;
      discount?: number;
      vatRate?: number;
    }) => replaceTicketItemsApi(id, items, discount, vatRate),
    onSuccess: (updated) => {
      queryClient.setQueryData(ticketKeys.detail(id), updated);
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}

export function useAddTicketPayment(id: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: (payload: { amount: number; method: PaymentMethod; note?: string | null }) =>
      addTicketPaymentApi(id, payload),
    onSuccess: (updated) => {
      queryClient.setQueryData(ticketKeys.detail(id), updated);
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}

export function useCancelTicketPayment(ticketId: number) {
  const queryClient = useQueryClient();
  return useMutation({
    mutationFn: ({ paymentId, reason }: { paymentId: number; reason: string }) =>
      cancelTicketPaymentApi(ticketId, paymentId, reason),
    onSuccess: (updated) => {
      queryClient.setQueryData(ticketKeys.detail(ticketId), updated);
      void queryClient.invalidateQueries({ queryKey: ticketKeys.all });
    },
  });
}
